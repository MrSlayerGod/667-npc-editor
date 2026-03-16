package com.npceditor;

/**
 * Launcher class that delegates to the JavaFX Application.
 * 
 * This is required because JavaFX's module system prevents the main class
 * from extending Application when running from a shaded/fat JAR.
 * The Launcher class acts as a bridge that calls App.main().
 */
public class Launcher {

    public static void main(String[] args) {
        App.main(args);
    }
}
