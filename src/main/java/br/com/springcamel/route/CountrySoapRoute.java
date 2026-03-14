package br.com.springcamel.route;

import br.com.springcamel.model.Country;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.support.builder.Namespaces;
import org.springframework.stereotype.Component;

@Component
public class CountrySoapRoute extends RouteBuilder {

    @Override
    public void configure() throws Exception {
        Namespaces ns = new Namespaces("m", "http://www.oorsprong.org/websamples.countryinfo");
        
        String soapRequest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<soap12:Envelope xmlns:soap12=\"http://www.w3.org/2003/05/soap-envelope\">\n" +
                "  <soap12:Body>\n" +
                "    <ListOfCountryNamesByName xmlns=\"http://www.oorsprong.org/websamples.countryinfo\">\n" +
                "    </ListOfCountryNamesByName>\n" +
                "  </soap12:Body>\n" +
                "</soap12:Envelope>";

        from("timer:soapTimer?period=60000&repeatCount=1&delay=15000")
            .routeId("fetchCountriesSoap")
            .setBody(constant(soapRequest))
            .setHeader(Exchange.HTTP_METHOD, constant("POST"))
            .setHeader(Exchange.CONTENT_TYPE, constant("application/soap+xml; charset=utf-8"))
            .to("http://webservices.oorsprong.org/websamples.countryinfo/CountryInfoService.wso?bridgeEndpoint=true")
            .log("Response received from SOAP service")
            .split().xpath("//m:tCountryCodeAndName", ns)
                .setHeader("isoCode").xpath("//m:sISOCode/text()", ns)
                .setHeader("countryName").xpath("//m:sName/text()", ns)
                .process(exchange -> {
                    String iso = exchange.getIn().getHeader("isoCode", String.class);
                    String name = exchange.getIn().getHeader("countryName", String.class);
                    Country country = new Country(iso, name);
                    exchange.getIn().setBody(country);
                })
                .to("jpa:br.com.springcamel.model.Country")
                .log("País ${body.name} (${body.isoCode}) processado");
    }
}
