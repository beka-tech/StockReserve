package et.stockreserve.application.common;

public sealed interface Result<V, E> permits Result.Success, Result.Failure {
    record Success<V, E>(V value) implements Result<V, E> {}
    record Failure<V, E>(E error) implements Result<V, E> {}
    // TODO D1: implement success(), failure(), and optionally match().
}
