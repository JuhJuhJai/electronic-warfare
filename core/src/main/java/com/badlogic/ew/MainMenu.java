package com.badlogic.ew;

import com.badlogic.gdx.Game;
import ew.server.Server;

/** {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms. */
public class MainMenu extends Game {
    private static final Server server = new Server();

    @Override
    public void create() {
        setScreen(new LoginScreen(server));
    }
}
