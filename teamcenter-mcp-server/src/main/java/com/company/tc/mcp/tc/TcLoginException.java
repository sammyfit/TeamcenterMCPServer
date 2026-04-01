package com.company.tc.mcp.tc;

public class TcLoginException extends RuntimeException {

    public TcLoginException(String message) {
        super(message);
    }

    public TcLoginException(String message, Throwable cause) {
        super(message, cause);
    }
}
