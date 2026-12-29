package io.github.matheuslealpa.apicore.it;

import java.util.HashSet;
import java.util.Set;

import io.github.matheuslealpa.apicore.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

    public enum Status {
        ACTIVE, SUSPENDED
    }

    private String name;

    private int price;

    @Enumerated(EnumType.STRING)
    private Status status;

    // Unique: duplicates are answered with 409 by the global handler.
    @Column(unique = true)
    private String sku;

    // Collection: blocked by the default RSQL whitelist, which only allows basic attributes.
    @ElementCollection(fetch = FetchType.EAGER)
    @Builder.Default
    private Set<String> tags = new HashSet<>();
}
