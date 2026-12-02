package edu.iit.cs513.adventure.game;

/** Distinguishes a completed turn from an obstacle or an already-finished game. */
public enum ActionStatus {
    APPLIED,
    BLOCKED,
    GAME_OVER,
    UNDONE,
    NO_HISTORY
}
