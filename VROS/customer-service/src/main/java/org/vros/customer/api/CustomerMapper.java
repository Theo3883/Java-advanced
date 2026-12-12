package org.vros.customer.api;

import org.vros.customer.domain.CustomerEntity;

public final class CustomerMapper {

    private CustomerMapper() {
    }

    public static CustomerResponse toResponse(CustomerEntity customer) {
        return CustomerResponse.builder()
                .id(customer.getId())
                .name(customer.getName())
                .email(customer.getEmail())
                .phone(customer.getPhone())
                .address(customer.getAddress())
                .lat(customer.getLat())
                .lng(customer.getLng())
                .userId(customer.getUserId())
                .userSubject(customer.getUserSubject())
                .build();
    }
}
