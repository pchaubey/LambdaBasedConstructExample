package com.example;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class FutureUtils {

    public static <T> MeasureableFuture<T> asMeasurableFuture(Supplier<CompletableFuture<T>> supplier) {
        return () -> supplier.get();
    }

    @FunctionalInterface
    interface MeasureableFuture<T> {
        CompletableFuture<T> fire();

        default MeasureableFuture<T> withEventLogging(String eventName, String message) {
            return () -> {
                long entryTime = Instant.now().toEpochMilli();
                Supplier calcEntryTime = () -> Instant.now().toEpochMilli() - entryTime;
                return this.fire().whenComplete((result, exception) -> {
                    if (exception == null) {
                        log.info("{} successfully completed took {}ms", eventName, calcEntryTime.get());
                    } else {
                        log.error("{} took {}ms with error: {}", eventName, calcEntryTime.get(), exception.getMessage());
                    }
                });
            };
        }
    }

    public static <T> FutureOfOptional<T> asFutureOfOptional(CompletableFuture<Optional<T>> futureOfOption) {
        return () -> futureOfOption;
    }

    @FunctionalInterface
    public interface FutureOfOptional<T> {

        //composes a future if optional has a value
        default <R> FutureOfOptional<R> map(Function<T, CompletableFuture<R>> next) {
            return () -> unwrap().thenCompose(optional ->
                optional.map(value -> next.apply(value).thenApply(res -> Optional.ofNullable(res)))
                        .orElseGet(() -> CompletableFuture.completedFuture(Optional.<R>empty()))
            );
        }

        //composes a future if optional has a value and flattens the optional of optional
        default <R> FutureOfOptional<R> flatMap(Function<T, CompletableFuture<Optional<R>>> next) {
            return () -> unwrap().thenCompose(optional ->
                    optional.map(value -> next.apply(value))
                            .orElseGet(() -> CompletableFuture.completedFuture(Optional.<R>empty()))
            );
        }

        //applies a mapping function on optional
        default <R> FutureOfOptional<R> thenApply(Function<T, R> next) {
            return () -> unwrap().thenApply(optional -> optional.flatMap(value -> Optional.ofNullable(next.apply(value))));
        }

        //applies filter function on optional
        default FutureOfOptional<T> filter(Predicate<T> predicate) {
            return () -> unwrap().thenApply(optional -> optional.filter(predicate));
        }

        //gets the value out of optional if it exists else use the provided value
        default CompletableFuture<T> orElseGet(Supplier<T> other) {
            return unwrap().thenApply(optional -> optional.orElseGet(other));
        }

        //gets the value out of optional if it exists and meets the check, else fails the future with provided exception
        default CompletableFuture<T> verify(Function<T, Boolean> check, Supplier<? extends RuntimeException> exceptionSupplier) {
            return unwrap().thenApply(optional -> optional.filter(internal -> check.apply(internal)).orElseThrow(exceptionSupplier));
        }

        //gets the value out of optional if it exists else fails the future with provided exception
        default CompletableFuture<T> orElseThrow(Supplier<? extends RuntimeException> exceptionSupplier) {
            return unwrap().thenApply(optional -> optional.orElseThrow(exceptionSupplier));
        }

        //returns underlying future of option
        CompletableFuture<Optional<T>> unwrap();
    }
}
