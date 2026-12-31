# frontier

Frontier is a Clojure library for tracking progress across threads. A frontier
holds a non-negative integer that can only increase. One thread can wait for
a target while another advances the frontier.

For example, a log consumer can publish the highest offset it has processed.
A reader waiting for offset 42 can continue even if the consumer reports
progress in batches and jumps from 40 to 45.

## Getting started

You can install Frontier from [Clojars](https://clojars.org/de.dixieflatline/frontier).

## Tracking progress

`frontier.core` defines the `Frontier` protocol. `frontier.atomic` provides
a thread-safe, in-memory implementation backed by a Clojure atom.

```clojure
(require '[frontier.core :as f]
         '[frontier.atomic :refer [atomic-frontier]])

(def offset (atomic-frontier 40))

(f/current offset)     ;; => 40
(f/advance! offset 45) ;; => 45
(f/advance! offset 43) ;; => 45
(f/step! offset)       ;; => 46
```

Use `advance!` to publish an absolute position and `step!` to increment it
by one. If the supplied position is equal to or below the current position,
`advance!` leaves the frontier unchanged. Both operations return the resulting
position.

If you process records out of order, track gaps separately. Advancing to 45
releases readers waiting for any earlier offset.

## Waiting for progress

`await!` blocks the calling thread until the frontier reaches or exceeds
the target, or the timeout expires. It returns the value it observed, which
can be higher than the target. On timeout it returns the supplied fallback.

```clojure
(def processed (atomic-frontier)) ;; starts at 0
(def reader (future (f/await! processed 42 5000 :timeout)))

(f/advance! processed 45)
@reader                            ;; => 45
```

If the target has already been reached, `await!` returns immediately.
Use a timeout of `0` to check without waiting.

```clojure
(f/await! processed 42 0 :timeout) ;; => 45
(f/await! processed 50 0 :timeout) ;; => :timeout
```

## Arguments

The atomic implementation throws `IllegalArgumentException` for invalid
arguments.

| Call | Accepted values |
| --- | --- |
| `(atomic-frontier initial)` | `initial` is a nonnegative integer and defaults to `0`. |
| `(f/advance! frontier n)` | `n` is a positive integer. |
| `(f/await! frontier n timeout-ms timeout-val)` | `n` and `timeout-ms` are nonnegative integers. The timeout in milliseconds cannot exceed `Long/MAX_VALUE`. `timeout-val` can be any value. |

## Development

Run `lein test` to execute the test suite. New implementations can reuse
the functions in [frontier.contract](test/frontier/contract.clj) by binding
`*frontier*` to a fresh frontier for each test. See the
[atomic tests](test/frontier/atomic_test.clj) for an example.