package br.com.springcamel.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "product")
@JsonIgnoreProperties(ignoreUnknown = true)
public class Product {
    @Id
    private Long id;
    private String title;
    private Double price;
    @Column(columnDefinition = "TEXT")
    private String description;
    private String category;
    private String image;
}
