package ew.engine;

/// Thrown by a switch over an enum which doesn't have a case for the given type. This is its own exception so that it's known to be
/// because of that (see FullImplementationTest), rather than because the type was given something invalid.
public class NotImplementedException extends IllegalArgumentException {
    /// What there's no case for. The type inside of a {@link ew.engine.cards.effects.ReplacementChange}, if it's the one missing.
    public final transient Enum<?> type;

    public NotImplementedException(Enum<?> type, String message) {
        super(message);
        this.type = type;
    }
}
