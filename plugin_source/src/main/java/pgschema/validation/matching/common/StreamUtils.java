package pgschema.validation.matching.common;

import java.util.ArrayList;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public class StreamUtils {
    public static <T1, T2, R> Stream<R> outerJoinStreams(Stream<T1> stream1,
                                                         Stream<T2> stream2,
                                                         BiFunction<Optional<T1>, Optional<T2>, R> joinFunction) {
        var col1 = stream1.toList();
        if (col1.isEmpty()) {
            return stream2.map(Optional::of).map(x -> joinFunction.apply(Optional.empty(),
                    x)
            );
        }

        var col2 = stream2.toList();
        if (col2.isEmpty()) {
            return col1.stream().map(Optional::of).map(x -> joinFunction.apply(x, Optional.empty()));
        }

        return col1.stream().map(Optional::of).flatMap(
                x -> col2.stream().map(Optional::of).map(
                        y -> joinFunction.apply(x, y)
                )
        );
//
//        var it1 = stream1.iterator();
//
//        if (!it1.hasNext()) {
//            return stream2.map(Optional::of).map(x -> joinFunction.apply(Optional.empty(),
//                    x)
//            );
//        }
//
//        var stream1Copy = Stream.generate(() -> null)
//                .takeWhile(x -> it1.hasNext())
//                .map(n -> it1.next());
//
//        var it2 = stream2.iterator();
//        if (!it2.hasNext()) {
//            return stream1Copy.map(Optional::of).map(x -> joinFunction.apply(x, Optional.empty()));
//        }
//
//        var stream2Copy = Stream.generate(() -> null)
//                .takeWhile(x -> it2.hasNext())
//                .map(n -> it2.next());
//
//        return outerJoinNonEmptyStreams(
//                stream1Copy,
//                stream2Copy,
//                joinFunction
//        );
    }

    private static <T1, T2, R> Stream<R> outerJoinNonEmptyStreams(Stream<T1> stream1,
                                                                  Stream<T2> stream2,
                                                                  BiFunction<Optional<T1>, Optional<T2>, R> joinFunction) {

        final var col2 = new ArrayList<T2>();
        var it1 = stream1.iterator();

        var first = it1.next();
        var stream1FirstJoined = stream2.map(
                x -> {
                    col2.add(x);
                    return joinFunction.apply(Optional.of(first), Optional.of(x));
                }
        );

        Stream<R> stream1RestJoined = it1.hasNext() ? Stream.iterate(
                it1.next(),
                x -> it1.hasNext(),
                x -> it1.next()
        ).flatMap(
                x -> col2.stream().map(
                        y -> joinFunction.apply(Optional.of(x), Optional.of(y))
                )
        ) : Stream.empty();

        // TODO: this method only works if when we do 'concat'
        return Stream.concat(
                        stream1FirstJoined,
                        stream1RestJoined
                )
                .sequential();
    }
}
