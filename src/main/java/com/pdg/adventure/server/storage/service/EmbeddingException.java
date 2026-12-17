package com.pdg.adventure.server.storage.service;

/** An adventure's locations, containers and items cannot be put into its document; the message names the cause. */
class EmbeddingException extends RuntimeException {
    EmbeddingException(String aMessage) {
        super(aMessage);
    }
}
