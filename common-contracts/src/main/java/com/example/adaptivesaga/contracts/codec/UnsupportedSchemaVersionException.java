package com.example.adaptivesaga.contracts.codec;

/** The message declares a {@code schemaVersion} this build does not understand. */
public class UnsupportedSchemaVersionException extends MalformedMessageException {

    private static final long serialVersionUID = 1L;

    private final int schemaVersion;

    public UnsupportedSchemaVersionException(int schemaVersion, int supportedVersion) {
        super("unsupported schemaVersion " + schemaVersion + "; this build supports " + supportedVersion);
        this.schemaVersion = schemaVersion;
    }

    public int schemaVersion() {
        return schemaVersion;
    }
}
