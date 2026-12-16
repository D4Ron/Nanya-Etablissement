package com.nanya.etablissement.core.notify;

/** Sends one message through a provider. Returns the provider's id; throws on failure. */
public interface Gateway {
    Channel channel();

    String send(String to, String body) throws Exception;
}
