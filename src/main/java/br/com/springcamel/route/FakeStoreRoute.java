package br.com.springcamel.route;

import br.com.springcamel.model.Product;
import br.com.springcamel.model.Cart;
import br.com.springcamel.model.User;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.component.jackson.JacksonDataFormat;
import org.apache.camel.component.jackson.ListJacksonDataFormat;
import org.springframework.stereotype.Component;

@Component
public class FakeStoreRoute extends RouteBuilder {

    @Override
    public void configure() throws Exception {
        
        // Data formats para as listas
        ListJacksonDataFormat productListFormat = new ListJacksonDataFormat(Product.class);
        ListJacksonDataFormat cartListFormat = new ListJacksonDataFormat(Cart.class);
        ListJacksonDataFormat userListFormat = new ListJacksonDataFormat(User.class);

        // Rota para Products
        from("timer:productsTimer?period=60000&repeatCount=1")
            .routeId("fetchProducts")
            .to("https://fakestoreapi.com/products?bridgeEndpoint=true")
            .unmarshal(productListFormat)
            .split(body())
            .to("jpa:br.com.springcamel.model.Product")
            .log("Produto ${body.id} processado com sucesso");

        // Rota para Carts
        from("timer:cartsTimer?period=60000&repeatCount=1&delay=5000")
            .routeId("fetchCarts")
            .to("https://fakestoreapi.com/carts?bridgeEndpoint=true")
            .unmarshal(cartListFormat)
            .split(body())
            .to("jpa:br.com.springcamel.model.Cart")
            .log("Carrinho ${body.id} processado com sucesso");

        // Rota para Users
        from("timer:usersTimer?period=60000&repeatCount=1&delay=10000")
            .routeId("fetchUsers")
            .to("https://fakestoreapi.com/users?bridgeEndpoint=true")
            .unmarshal(userListFormat)
            .split(body())
            .to("jpa:br.com.springcamel.model.User")
            .log("Usuário ${body.id} processado com sucesso");
    }
}
