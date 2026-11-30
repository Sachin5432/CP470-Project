package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One finished quiz, saved in the database for the admin dashboard.
 *
 * Because it is stored in the database, it is still there after the app or phone
 * restarts. It is only removed if the app is uninstalled or an admin presses
 * Reset Demo Data.
 *
 * Lists are stored as simple text with commas, for example "80,77,71",
 * so they are easy to read in Android Studio's Database Inspector.
 */
@Entity(tableName = "quiz_attempts")
public class QuizAttempt {

    /** The source for a quiz the student answered by hand. */
    public static final String SOURCE_MANUAL = "manual";

    /** The start of the source for a quiz filled by Demo fill, for example "preset:TECH". */
    public static final String SOURCE_PRESET_PREFIX = "preset:";

    @PrimaryKey(autoGenerate = true)
    public long attemptId;

    /** When the quiz was finished, in milliseconds since 1970. */
    public long takenAt;

    /** The 35 answers in question order, for example "4,3,-2,1". -2 means "didn't take it". */
    @NonNull
    public String responses;

    /** The score for each tag, for example "TECH:92,DESIGN:40". */
    @NonNull
    public String tagScores;

    /** The top program matches, best first, for example "MINOR_UX,MINOR_DIGITAL_HUMANITIES". */
    @NonNull
    public String topProgramIds;

    /** The match score of each top program, in the same order, for example "88,88". */
    @NonNull
    public String topScores;

    /** "manual", or "preset:" followed by the preset used. */
    @NonNull
    public String source;

    /** Room uses this empty constructor when it reads a row from the database. */
    public QuizAttempt() {
        this.responses = "";
        this.tagScores = "";
        this.topProgramIds = "";
        this.topScores = "";
        this.source = SOURCE_MANUAL;
    }

    /**
     * Makes an attempt from a finished quiz.
     *
     * @param tagScores  the score for each tag, from QuizScorer.toInterest
     * @param topMatches the best matches, best first
     * @param presetKey  the Demo fill preset used, or null if the student answered by hand
     */
    @Ignore
    public QuizAttempt(long takenAt, int[] responses, Map<String, Integer> tagScores,
                       List<ProgramMatch> topMatches, String presetKey) {
        this();
        this.takenAt = takenAt;

        // Answers: "4,3,-2,..."
        if (responses != null) {
            String text = "";
            for (int i = 0; i < responses.length; i++) {
                if (i > 0) {
                    text = text + ",";
                }
                text = text + responses[i];
            }
            this.responses = text;
        }

        // Tag scores: "TECH:92,DESIGN:40,..."
        if (tagScores != null) {
            String text = "";
            for (String tag : tagScores.keySet()) {
                if (!text.isEmpty()) {
                    text = text + ",";
                }
                text = text + tag + ":" + tagScores.get(tag);
            }
            this.tagScores = text;
        }

        // Top programs and their scores: "MINOR_UX,MINOR_DH" and "88,88"
        if (topMatches != null) {
            String ids = "";
            String scores = "";
            for (ProgramMatch match : topMatches) {
                if (match == null || match.programId == null) {
                    continue;
                }
                if (!ids.isEmpty()) {
                    ids = ids + ",";
                    scores = scores + ",";
                }
                ids = ids + match.programId;
                scores = scores + match.matchPercent;
            }
            this.topProgramIds = ids;
            this.topScores = scores;
        }

        if (presetKey == null || presetKey.isEmpty()) {
            this.source = SOURCE_MANUAL;
        } else {
            this.source = SOURCE_PRESET_PREFIX + presetKey;
        }
    }

    /** True if this quiz was filled by Demo fill. */
    public boolean isPreset() {
        return source != null && source.startsWith(SOURCE_PRESET_PREFIX);
    }

    /** Reads the tag scores text back into a map, for example TECH to 92. */
    public Map<String, Integer> tagScoreMap() {
        Map<String, Integer> scores = new LinkedHashMap<>();
        if (tagScores == null || tagScores.isEmpty()) {
            return scores;
        }

        String[] parts = tagScores.split(",");
        for (String part : parts) {
            int colon = part.indexOf(':');
            if (colon <= 0) {
                continue;   // not in "TAG:score" form, so skip it
            }
            String tag = part.substring(0, colon).trim();
            String number = part.substring(colon + 1).trim();
            try {
                scores.put(tag, Integer.parseInt(number));
            } catch (NumberFormatException e) {
                // A damaged entry is skipped instead of crashing the dashboard.
            }
        }
        return scores;
    }

    /** Reads the top program ids text back into a list, best first. */
    public List<String> topProgramIdList() {
        List<String> ids = new ArrayList<>();
        if (topProgramIds == null || topProgramIds.isEmpty()) {
            return ids;
        }
        String[] parts = topProgramIds.split(",");
        for (String part : parts) {
            String id = part.trim();
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return ids;
    }
}
