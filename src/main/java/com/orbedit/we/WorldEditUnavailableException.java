package com.orbedit.we;

/** Thrown when WorldEdit state needed for an operation is missing (e.g. no selection). */
public class WorldEditUnavailableException extends Exception {
    public WorldEditUnavailableException(String message) {
        super(message);
    }
}
