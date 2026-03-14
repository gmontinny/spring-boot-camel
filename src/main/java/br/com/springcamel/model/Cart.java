package br.com.springcamel.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.Data;
import java.util.List;

@Data
@Entity
@Table(name = "cart")
@JsonIgnoreProperties(ignoreUnknown = true)
public class Cart {
    @Id
    private Long id;
    private Long userId;
    private String date;

    @ElementCollection
    @CollectionTable(name = "cart_products", joinColumns = @JoinColumn(name = "cart_id"))
    private List<CartProduct> products;

    @Data
    @Embeddable
    public static class CartProduct {
        private Long productId;
        private Integer quantity;
    }
}
