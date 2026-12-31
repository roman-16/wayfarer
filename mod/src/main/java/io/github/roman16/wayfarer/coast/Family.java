package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.people.Person.Who;
import java.util.List;
import java.util.stream.Stream;

public enum Family {
    BUILDERS(Who.BOATBUILDER, Who.COOK),
    CHILDS(Who.FISHERMAN, Who.NET_MENDER, Who.CHILD),
    HERS(Who.FISHERWOMAN, Who.MEASURER),
    TWINS(Who.OLDER_TWIN, Who.YOUNGER_TWIN);

    private final List<Who> folk;

    Family(Who... folk) {
        this.folk = List.of(folk);
    }

    List<Who> folk() {
        return folk;
    }

    int beds() {
        return folk.size();
    }

    static List<Who> everyone() {
        return Stream.of(values()).flatMap(family -> family.folk.stream()).toList();
    }

    static Family of(Who who) {
        return Stream.of(values()).filter(family -> family.folk.contains(who)).findFirst().orElseThrow();
    }
}
