(ns frontier.core)

(defprotocol Frontier
  "Tracks a numeric value that never decreases and lets callers wait for it
  to reach or exceed a threshold."

  (current [this]
    "Returns the current value of the frontier.")

  (advance! [this n]
    "Raises the frontier to `n` if `n` exceeds its current value.
    Returns the resulting value, even if it is unchanged.
    `n` must be a positive integer.")

  (step! [this]
    "Increments the frontier by one and returns the new value.")

  (await! [this n timeout-ms timeout-val]
    "Waits up to `timeout-ms` milliseconds for the frontier to reach or exceed
    `n`. Returns the observed value, or `timeout-val` if the wait times out.
    Returns immediately if the frontier is already at or above `n`.
    Both `n` and `timeout-ms` must be nonnegative integers.
    `timeout-ms` must not exceed `Long/MAX_VALUE`."))