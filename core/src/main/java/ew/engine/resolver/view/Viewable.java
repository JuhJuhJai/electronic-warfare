package ew.engine.resolver.view;

public interface Viewable {
    /// Returns the class that can instantiate this as a view.
    Class<? extends View> viewClass();
}
