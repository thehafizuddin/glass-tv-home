package com.gathin.tvhome;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WeeklyAyahTest {

    @Test
    public void surahVerseCountsAddUpToTheWholeQuran() {
        int sum = 0;
        for (int n : WeeklyAyah.VERSES_PER_SURAH) sum += n;
        assertEquals(114, WeeklyAyah.VERSES_PER_SURAH.length);
        assertEquals(WeeklyAyah.TOTAL_VERSES, sum);
    }

    @Test
    public void every_verse_comes_up_once_in_a_full_cycle() {
        Set<String> seen = new HashSet<>();
        for (int day = 0; day < WeeklyAyah.TOTAL_VERSES; day++) {
            String key = WeeklyAyah.keyFor(day);
            String[] parts = key.split(":");
            int surah = Integer.parseInt(parts[0]);
            int verse = Integer.parseInt(parts[1]);
            assertTrue(key, surah >= 1 && surah <= 114);
            assertTrue(key, verse >= 1 && verse <= WeeklyAyah.VERSES_PER_SURAH[surah - 1]);
            assertTrue("repeated " + key, seen.add(key));
        }
        assertEquals(WeeklyAyah.TOTAL_VERSES, seen.size());
    }

    @Test
    public void day_zero_is_al_fatihah_one() {
        assertEquals("1:1", WeeklyAyah.keyFor(0));
    }
}
