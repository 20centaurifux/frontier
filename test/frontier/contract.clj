(ns frontier.contract
  (:require [clojure.test :refer [is]]
            [frontier.core :as f]))

(def ^:dynamic *frontier*
  "A fresh frontier starting at zero, bound by the implementation's fixture.")

(defn starts-at-zero []
  (is (= 0 (f/current *frontier*))))

(defn advances-monotonically []
  (is (= 3 (f/advance! *frontier* 3)))
  (is (= 3 (f/advance! *frontier* 3)))
  (is (= 3 (f/advance! *frontier* 1)))
  (is (= 3 (f/current *frontier*))))

(defn rejects-invalid-advances []
  (doseq [n [-1 0 nil 1.5]]
    (is (thrown? IllegalArgumentException (f/advance! *frontier* n))))
  (is (= 0 (f/current *frontier*))))

(defn steps-by-one []
  (f/advance! *frontier* 3)
  (is (= 4 (f/step! *frontier*)))
  (is (= 4 (f/current *frontier*))))

(defn returns-observed-value []
  (is (= 0 (f/await! *frontier* 0 0 :timeout)))
  (f/advance! *frontier* 5)
  (is (= 5 (f/await! *frontier* 3 0 :timeout))))

(defn returns-timeout-value []
  (is (= :pending (f/await! *frontier* 1 0 :pending)))
  (is (nil? (f/await! *frontier* 1 10 nil))))

(defn waits-for-threshold [wait-until-registered]
  (let [first-reader (future (f/await! *frontier* 2 5000 :timeout))
        second-reader (future (f/await! *frontier* 4 5000 :timeout))]
    (try
      (is (wait-until-registered 2))
      (f/step! *frontier*)
      (is (not (realized? first-reader)))
      (f/advance! *frontier* 3)
      (is (= 3 (deref first-reader 2000 :timeout)))
      (is (not (realized? second-reader)))
      (f/step! *frontier*)
      (is (= 4 (deref second-reader 2000 :timeout)))
      (finally
        (future-cancel first-reader)
        (future-cancel second-reader)))))

(defn- run-concurrently [work inputs]
  (let [barrier (java.util.concurrent.CyclicBarrier. (count inputs))
        workers (mapv (fn [input]
                        (future
                          (.await barrier 5 java.util.concurrent.TimeUnit/SECONDS)
                          (work input)))
                      inputs)]
    (try
      (doseq [worker workers]
        (is (not= :timeout (deref worker 6000 :timeout))))
      (finally
        (run! future-cancel workers)))))

(defn concurrent-steps []
  (run-concurrently (fn
                      [n]
                      (dotimes [_ n] (f/step! *frontier*)))
                    (repeat 4 1000))
  (is (= 4000 (f/current *frontier*))))

(defn concurrent-advances []
  (run-concurrently #(f/advance! *frontier* %) [10 50 20 30])
  (is (= 50 (f/current *frontier*))))

(defn rejects-invalid-await-arguments []
  (is (thrown? IllegalArgumentException (f/await! *frontier* -1 0 :timeout)))
  (is (thrown? IllegalArgumentException (f/await! *frontier* 0 -1 :timeout)))
  (is (thrown? IllegalArgumentException (f/await! *frontier* 1.5 0 nil)))
  (is (thrown? IllegalArgumentException (f/await! *frontier* 1 0.5 nil))))

(defn checks-timeout-bounds []
  (let [too-large (inc' Long/MAX_VALUE)]
    (is (= 0 (f/await! *frontier* 0 Long/MAX_VALUE nil)))
    (doseq [n [0 1]]
      (is (thrown? IllegalArgumentException (f/await! *frontier* n too-large nil))))
    (is (= :pending (f/await! *frontier* too-large 0 :pending)))))