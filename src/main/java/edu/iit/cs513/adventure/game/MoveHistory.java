package edu.iit.cs513.adventure.game;

/** One completed player move, displayed newest first in the browser. */
public record MoveHistory(int turn, Direction direction, Position from, Position to) {
}
