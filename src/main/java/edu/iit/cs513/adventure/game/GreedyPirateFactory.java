package edu.iit.cs513.adventure.game;

/** Creates the pirate that uses the original larger-axis chase strategy. */
public final class GreedyPirateFactory extends PirateShipFactory {
    @Override
    public PirateShip create(Position start, OceanMap map) {
        return new GreedyPirateShip(start, map);
    }
}
