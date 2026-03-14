package br.com.springcamel.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "users")
@JsonIgnoreProperties(ignoreUnknown = true)
public class User {
    @Id
    private Long id;
    private String email;
    private String username;
    private String password;
    
    @Embedded
    private Name name;
    
    @Embedded
    private Address address;
    
    private String phone;

    @Data
    @Embeddable
    public static class Name {
        private String firstname;
        private String lastname;
    }

    @Data
    @Embeddable
    public static class Address {
        private String city;
        private String street;
        private Integer number;
        private String zipcode;
        @Embedded
        private Geolocation geolocation;
    }

    @Data
    @Embeddable
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Geolocation {
        private String lat;
        @JsonProperty("long")
        @Column(name = "long_val")
        private String longitude;
    }
}
