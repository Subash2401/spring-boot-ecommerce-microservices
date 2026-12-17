package com.subash.productservice.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Document(collection = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Product {
	@Id
	private String id;
	private String name;
	private String description;
	private BigDecimal price;
	private long quantity;
	@Version
	private Long version;
	// Never in the API: it contains other customers' order ids
	@JsonIgnore
	private List<StockHold> holds = new ArrayList<>();
}
