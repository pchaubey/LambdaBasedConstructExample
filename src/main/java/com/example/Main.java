package com.example;

import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

public class Main {

    private static Random random = new java.util.Random();

    public static void main(String[] args) {
        //convert any future in a MeasurableFuture
        //you focus on business logic while measuring turn-around time is handled by the construct
        CompletableFuture<String> measurableFuture = FutureUtils.asMeasurableFuture(Main::sayHelloFuture)
                .withEventLogging("SayHelloEvent", "Saying Hello").fire();


        //apply chain of future operations on an optional value
        //transformations are easy to follow with this construct
        CompletableFuture<String> res1 = FutureUtils.asFutureOfOptional(getFutureWithOptionalIntValue())
                .map(value -> processAndReturnFuture(value))
                .flatMap(value -> processAndReturnOptionalFuture(value))
                .thenApply(value -> value + " - thenApplied")
                .orElseThrow(() -> new RuntimeException("No value present in option"));


        res1.handle((value, ex) -> {
            if (ex != null) {
                System.out.println("Error: " + ex.getMessage());
                return null;
            } else {
                System.out.println("value received");
                return value;
            }
        }).join();

        CompletableFuture<Optional<String>> res2 = FutureUtils.asFutureOfOptional(getFutureWithOptionalIntValue())
                .map(value -> processAndReturnFuture(value))
                .flatMap(value -> processAndReturnOptionalFuture(value))
                .thenApply(value -> value + " - thenApplied2")
                .unwrap();

        System.out.println(res2.join().orElse("No value found"));
    }


    private static CompletableFuture<String> sayHelloFuture() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            return "Hello, World!";
        });
    }

    private static CompletableFuture<Optional<Integer>> getFutureWithOptionalIntValue() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            return Optional.of(random.nextInt(3));
        });
    }

    private static CompletableFuture<Integer> processAndReturnFuture(int value) {
        return CompletableFuture.supplyAsync(() -> value + 1);
    }

    private static CompletableFuture<Optional<String>> processAndReturnOptionalFuture(int value) {
        return value % 2 == 0 ? CompletableFuture.completedFuture(Optional.of("processed"))
                : CompletableFuture.completedFuture(Optional.empty());
    }

}
