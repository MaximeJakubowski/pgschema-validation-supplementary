package pgschema.validation.matching;

import java.util.Collection;
import java.util.function.Function;
import java.util.stream.Stream;

public interface TypeMatchingStrategy<Matched, Matchee> {
    Stream<Matched> match(Matchee matchee,
            Collection<Matched> toMatch);

    default Function<Matchee, Stream<Matched>> prepareMatcher(Collection<Matched> toMatch) {
        return matchee -> match(matchee, toMatch);
    }
}
