package com.lakeshorestudios.nextwave.data.api

/**
 * Lake name as used by next-wave-api. stations.json spells Ägerisee "Aegerisee".
 */
internal fun serverLakeName(stationLakeName: String): String =
    if (stationLakeName == "Aegerisee") "Ägerisee" else stationLakeName
