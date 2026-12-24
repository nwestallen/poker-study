(ns app.test-runner
  (:require [cljs.test :as test :refer-macros [run-tests]]
            [app.utils.equity-test]
            [app.utils.equity.input-test]
            [app.utils.hand-rank-test]
            [app.utils.hand-test]
            [app.utils.pokerstars-test]
            [app.utils.postflop-test]
            [app.utils.resolution-test]
            [app.utils.scenario-test]
            [app.utils.range-test]
            [app.utils.tablelogic-test]))

(defmethod test/report [::test/default :end-run-tests] [summary]
  (when-not (test/successful? summary)
    (set! (.-exitCode js/process) 1)))

(defn -main []
  (run-tests 'app.utils.equity-test 'app.utils.equity.input-test 'app.utils.hand-rank-test
             'app.utils.hand-test 'app.utils.pokerstars-test 'app.utils.postflop-test
             'app.utils.resolution-test 'app.utils.scenario-test 'app.utils.range-test
             'app.utils.tablelogic-test))

(set! *main-cli-fn* -main)
