package com.example.data

import com.example.model.ClassRoom
import com.example.model.ExamMark
import com.example.model.PortalConfig
import com.example.model.Student
import com.example.model.sortStudentsByRollNo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object WebRtdbBridge {

    suspend fun pullClasses(rtdbKey: String): Result<List<ClassRoom>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = rtdbKey.trim()
            require(cleanKey.isNotEmpty()) { "Enter your Web Portal RTDB Key or path ID." }
            val endpoint = "${PortalConfig.RTDB_BASE_URL}/${PortalConfig.RTDB_APP_ID}/masterProfiles/$cleanKey.json"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                throw IllegalStateException("RTDB pull failed (HTTP $code): ${body.take(140)}")
            }
            if (body.isBlank() || body == "null") {
                return@runCatching emptyList()
            }
            parseLegacyRtdbPayload(JSONObject(body))
        }
    }

    suspend fun pushClasses(rtdbKey: String, classes: List<ClassRoom>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = rtdbKey.trim()
            require(cleanKey.isNotEmpty()) { "Enter your Web Portal RTDB Key." }
            val payload = encodeLegacyRtdbPayload(classes)
            val endpoint = "${PortalConfig.RTDB_BASE_URL}/${PortalConfig.RTDB_APP_ID}/masterProfiles/$cleanKey.json"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                throw IllegalStateException("RTDB push failed (HTTP $code): ${err.take(140)}")
            }
        }
    }

    private fun parseLegacyRtdbPayload(root: JSONObject): List<ClassRoom> {
        val savedClasses = root.opt("savedClasses")
        val allStudents = root.optJSONObject("allStudents") ?: JSONObject()
        val allAttendance = root.optJSONObject("allAttendance") ?: JSONObject()

        val classEntries = mutableListOf<Pair<String, String>>()
        when (savedClasses) {
            is JSONArray -> {
                for (i in 0 until savedClasses.length()) {
                    val obj = savedClasses.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    val name = obj.optString("name").ifBlank { "Imported Class" }
                    classEntries += id to name
                }
            }
            is JSONObject -> {
                val keys = savedClasses.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val obj = savedClasses.optJSONObject(k) ?: continue
                    val id = obj.optString("id").ifBlank { k }
                    val name = obj.optString("name").ifBlank { "Imported Class" }
                    classEntries += id to name
                }
            }
        }

        return classEntries.mapIndexed { idx, (clsId, clsName) ->
            val rawStu = allStudents.opt(clsId)
            val students = mutableListOf<Student>()
            fun parseStudentObj(sObj: JSONObject) {
                val sid = sObj.optString("id").ifBlank { return }
                val roll = sObj.optString("rollNo")
                val sName = sObj.optString("name").ifBlank { return }
                val sEmail = PortalConfig.normalizeEmail(sObj.optString("email"))
                val sCode = sObj.optString("studentCode")
                val marksArr = sObj.optJSONArray("marks") ?: JSONArray()
                val marks = buildList {
                    for (mIdx in 0 until marksArr.length()) {
                        val mObj = marksArr.optJSONObject(mIdx) ?: continue
                        val subj = mObj.optString("subject").ifBlank { continue }
                        add(
                            ExamMark(
                                id = mObj.optLong("id", System.currentTimeMillis() + mIdx),
                                subject = subj,
                                obtained = mObj.optDouble("obtained", 0.0),
                                max = mObj.optDouble("max", 100.0)
                            )
                        )
                    }
                }
                students += Student(
                    id = sid,
                    rollNo = roll,
                    name = sName,
                    email = sEmail,
                    studentCode = sCode,
                    marks = marks
                )
            }

            when (rawStu) {
                is JSONArray -> {
                    for (i in 0 until rawStu.length()) {
                        rawStu.optJSONObject(i)?.let { parseStudentObj(it) }
                    }
                }
                is JSONObject -> {
                    val sKeys = rawStu.keys()
                    while (sKeys.hasNext()) {
                        rawStu.optJSONObject(sKeys.next())?.let { parseStudentObj(it) }
                    }
                }
            }

            val clsAttObj = allAttendance.optJSONObject(clsId) ?: JSONObject()
            val attMap = buildMap<String, Map<String, String>> {
                val dKeys = clsAttObj.keys()
                while (dKeys.hasNext()) {
                    val dateKey = dKeys.next()
                    val dayObj = clsAttObj.optJSONObject(dateKey) ?: continue
                    put(dateKey, buildMap {
                        val stKeys = dayObj.keys()
                        while (stKeys.hasNext()) {
                            val sid = stKeys.next()
                            put(sid, dayObj.optString(sid))
                        }
                    })
                }
            }

            ClassRoom(
                id = clsId,
                name = clsName,
                sortOrder = System.currentTimeMillis() + idx,
                students = sortStudentsByRollNo(students),
                attendance = attMap
            )
        }
    }

    private fun encodeLegacyRtdbPayload(classes: List<ClassRoom>): JSONObject {
        val savedClassesArr = JSONArray()
        val allStudentsObj = JSONObject()
        val allAttendanceObj = JSONObject()

        classes.forEach { cls ->
            savedClassesArr.put(JSONObject().apply {
                put("id", cls.id)
                put("name", cls.name)
            })
            val sArr = JSONArray()
            cls.students.forEach { st ->
                sArr.put(JSONObject().apply {
                    put("id", st.id)
                    put("rollNo", st.rollNo)
                    put("name", st.name)
                    put("email", st.email)
                    put("studentCode", st.studentCode)
                    put("marks", JSONArray().apply {
                        st.marks.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("subject", m.subject)
                                put("obtained", m.obtained)
                                put("max", m.max)
                            })
                        }
                    })
                })
            }
            allStudentsObj.put(cls.id, sArr)
            allAttendanceObj.put(cls.id, JSONObject().apply {
                cls.attendance.forEach { (dateKey, dayMap) ->
                    put(dateKey, JSONObject().apply {
                        dayMap.forEach { (sid, stVal) -> put(sid, stVal) }
                    })
                }
            })
        }

        return JSONObject().apply {
            put("savedClasses", savedClassesArr)
            put("allStudents", allStudentsObj)
            put("allAttendance", allAttendanceObj)
            put("lastSyncedFromAndroid", System.currentTimeMillis())
        }
    }
}
