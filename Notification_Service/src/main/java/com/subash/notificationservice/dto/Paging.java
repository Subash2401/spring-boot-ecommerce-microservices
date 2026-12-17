package com.subash.notificationservice.dto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

// Fixed sort, so a client's sort field can never cause an error
public final class Paging {

	public static final int MAX_PAGE_SIZE = 50;

	private Paging() {
	}

	public static Pageable of(Pageable requested, Sort sort) {
		int size = Math.min(requested.getPageSize(), MAX_PAGE_SIZE);
		return PageRequest.of(requested.getPageNumber(), size, sort);
	}
}
