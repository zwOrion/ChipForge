package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.model.LogicGraph;

public interface CuringService {
    CurePreview previewCost(ChipSnapshot chip);

    CureResult seal(ChipSnapshot chip);

    AdjustResult adjust(ChipSnapshot chip);

    SaveDraftResult saveDraft(ChipSnapshot chip, LogicGraph graph, FaceConfig faces);
}
