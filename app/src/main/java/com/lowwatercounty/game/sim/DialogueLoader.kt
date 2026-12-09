package com.lowwatercounty.game.sim

import org.json.JSONArray

object DialogueLoader {
    fun parse(json: String): List<DialogueNodeData> {
        val arr = JSONArray(json)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val choicesArr = obj.getJSONArray("choices")
                val choices = buildList {
                    for (j in 0 until choicesArr.length()) {
                        val c = choicesArr.getJSONObject(j)
                        add(
                            DialogueChoiceData(
                                text = c.getString("text"),
                                outcome = c.getString("outcome")
                            )
                        )
                    }
                }
                add(
                    DialogueNodeData(
                        id = obj.getString("id"),
                        speaker = NpcId.fromId(obj.getString("speaker")),
                        expression = obj.getString("expression"),
                        condition = obj.getString("when"),
                        line = obj.getString("line"),
                        choices = choices
                    )
                )
            }
        }
    }
}
