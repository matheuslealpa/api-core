package io.github.matheuslealpa.apicore.summary;

/**
 * A summary field that is not allowed, does not support the operation or has too many groups. Responded as 400.
 */
public class InvalidSummaryException extends RuntimeException {

    private final String property;

    public InvalidSummaryException(String property, String message) {
        super(message);
        this.property = property;
    }

    public String getProperty() {
        return property;
    }
}
