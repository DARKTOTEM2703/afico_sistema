package com.afico.application.port.out;

import com.afico.domain.model.Client;

import java.util.Optional;

/**
 * Output Port: Load Client
 * Defines the contract for loading client data.
 */
public interface LoadClientPort {

    Optional<Client> loadClientById(Long id);

    Optional<Client> loadClientByMagicLinkToken(java.util.UUID token);


    Optional<Client> loadClientByPhone(String phone);
}
