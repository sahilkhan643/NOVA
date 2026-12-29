package com.nova.address.service;

import com.nova.address.dto.AddressRequest;
import com.nova.address.dto.AddressResponse;
import com.nova.address.entity.CustomerAddress;
import com.nova.address.repository.AddressRepository;
import com.nova.auth.repository.UserAccountRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class AddressService {
    private final AddressRepository addresses;
    private final UserAccountRepository users;

    public AddressService(AddressRepository addresses, UserAccountRepository users) {
        this.addresses = addresses; this.users = users;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> list(Long userId) {
        return addresses.findAllByUser_IdOrderByDefaultAddressDescCreatedAtDesc(userId).stream()
                .map(AddressResponse::from).toList();
    }

    public AddressResponse create(Long userId, AddressRequest request) {
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        List<CustomerAddress> existing = addresses.findAllByUser_IdOrderByDefaultAddressDescCreatedAtDesc(userId);
        boolean makeDefault = request.isDefault() || existing.isEmpty();
        if (makeDefault) {
            clearDefault(existing, null);
            addresses.flush();
        }
        CustomerAddress saved = addresses.save(new CustomerAddress(user, request.recipientName(), request.line1(),
                request.line2(), request.city(), request.region(), request.postalCode(), request.country(), makeDefault));
        return AddressResponse.from(saved);
    }

    public AddressResponse update(Long userId, Long addressId, AddressRequest request) {
        CustomerAddress address = owned(userId, addressId);
        boolean remainDefault = request.isDefault() || address.isDefault();
        if (request.isDefault()) {
            clearDefault(addresses.findAllByUser_IdOrderByDefaultAddressDescCreatedAtDesc(userId), addressId);
            addresses.flush();
        }
        address.update(request.recipientName(), request.line1(), request.line2(), request.city(), request.region(),
                request.postalCode(), request.country(), remainDefault);
        return AddressResponse.from(address);
    }

    public void delete(Long userId, Long addressId) {
        CustomerAddress address = owned(userId, addressId);
        boolean wasDefault = address.isDefault();
        List<CustomerAddress> existing = addresses.findAllByUser_IdOrderByDefaultAddressDescCreatedAtDesc(userId);
        addresses.delete(address);
        addresses.flush();
        if (wasDefault) {
            existing.stream().filter(value -> !value.getId().equals(addressId)).findFirst().ifPresent(value -> {
                value.setDefault(true);
                addresses.save(value);
            });
        }
    }

    private CustomerAddress owned(Long userId, Long addressId) {
        return addresses.findByIdAndUser_Id(addressId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Address not found"));
    }

    private void clearDefault(List<CustomerAddress> values, Long exceptId) {
        values.stream().filter(CustomerAddress::isDefault)
                .filter(value -> exceptId == null || !value.getId().equals(exceptId))
                .forEach(value -> value.setDefault(false));
    }
}
