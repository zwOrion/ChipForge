package com.github.zworion.logic;

import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.validation.ValidationResult;
import com.github.zworion.runtime.signal.SignalVector;

public interface LogicGraphEngine {
    ValidationResult validate(LogicGraph graph, FaceConfig faces);

    CompiledGraph compile(LogicGraph graph, FaceConfig faces);

    EvaluationResult evaluate(CompiledGraph graph, SignalVector inputs, int threshold);

    int complexityOf(LogicGraph graph);
}
