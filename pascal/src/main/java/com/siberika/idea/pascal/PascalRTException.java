package com.siberika.idea.pascal;

import consulo.localize.LocalizeValue;

/**
 * @author George Bakhtadze
 * @since 2015-01-29
 */
public class PascalRTException extends RuntimeException {
    public PascalRTException() {
    }

    public PascalRTException(LocalizeValue message) {
        super(message.get());
    }

    public PascalRTException(String message) {
        super(message);
    }

    public PascalRTException(String message, Throwable cause) {
        super(message, cause);
    }
}
