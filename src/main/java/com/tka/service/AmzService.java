package com.tka.service;

import com.tka.entity.AmzUser;

public interface AmzService {

    AmzUser registerUser(AmzUser user);

    /** @throws com.tka.exception.InvalidLoginException when credentials are wrong */
    AmzUser loginUser(String email, String password);

    /** @throws com.tka.exception.CustomerNotFoundException when the customer does not exist */
    AmzUser getUserById(Long userId);

    AmzUser updateCustomerProfile(Long userId, AmzUser user);

    void changePassword(Long userId, String oldPassword,
            String newPassword, String confirmPassword);
}
