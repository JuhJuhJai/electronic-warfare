package ew.engine.cards;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum CardAttribute {
    none,
    Human,
    Machine,
    Rock,
    Plant,
    Wind,
    Water,
    Flame,
    Beast,
    Divine,
    Ghoul,
    Ether,
    Ritual;

    public static Set<CardAttribute> getCopyable() { return Arrays.stream(values()).filter(CardAttribute::isCopyable).collect(Collectors.toCollection(java.util.LinkedHashSet::new));}
    public boolean isCopyable() { return this.ordinal() > 0; }
    public int toDeclared() { return this.ordinal(); }
    public static CardAttribute fromDeclared(int from) { return values()[from]; }
}
