layout(std430) buffer KirinoEngine_Debug_KirinoTrace {
    uint KirinoEngine_Debug_traceLimit;
    uint KirinoEngine_Debug_traceStage;
    uint KirinoEngine_Debug_traceTag;
    uint KirinoEngine_Debug_traceInvocation;
    uint KirinoEngine_Debug_traceCounters[KIRINO_DEBUG_COUNTERS];
    uvec4 KirinoEngine_Debug_traceRecords[];
};
