package edu.iit.cs513.adventure.game;

public final class GreedyPirateShip extends PirateShip {
    public GreedyPirateShip(Position start, OceanMap map) {
        super(start, map, new GreedyChaseStrategy());
    }

    @Override
    public PirateType getType() {
        return PirateType.GREEDY;
    }
}
