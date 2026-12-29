package com.nova.address.dto;

import com.nova.address.entity.CustomerAddress;

public record AddressResponse(Long id, String recipientName, String line1, String line2, String city,
                              String region, String postalCode, String country, boolean isDefault) {
    public static AddressResponse from(CustomerAddress address) {
        return new AddressResponse(address.getId(), address.getRecipientName(), address.getLine1(), address.getLine2(),
                address.getCity(), address.getRegion(), address.getPostalCode(), address.getCountry(), address.isDefault());
    }
}
