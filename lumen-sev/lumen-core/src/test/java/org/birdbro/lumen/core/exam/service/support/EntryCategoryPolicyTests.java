package org.birdbro.lumen.core.exam.service.support;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

import org.junit.jupiter.api.Test;

import org.birdbro.lumen.core.exam.entity.ExamRegistrationType;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The entry-category derivation proof (us-walkin-exam-anchor design D4): the two-arg
 * future-ness form — the fixed-anchor world makes past anchors the WALK-IN norm, so the
 * derivation keys on strictly-future vs everything else (the CREATE rule's own
 * dichotomy, kernel spec "Pre-Registration Support").
 *
 * @author birdbro
 */
class EntryCategoryPolicyTests {

    private final EntryCategoryPolicy policy = new EntryCategoryPolicy();

    private Date at(LocalDateTime moment) {
        return Date.from(moment.atZone(ZoneId.systemDefault()).toInstant());
    }

    @Test
    void aNullAnchorDerivesWalkIn() {
        Date now = at(LocalDateTime.now());
        assertEquals(ExamRegistrationType.WALK_IN, policy.deriveCategory(null, now),
                "a NULL anchor is a walk-in (the legacy NULL shape stays walk-in)");
    }

    @Test
    void aPastAnchorDerivesWalkIn() {
        // us-walkin-exam-anchor: the NEW reachable shape — the walk-in's stamped
        // registration moment re-read as the anchor hours later
        Date now = at(LocalDateTime.now());
        assertEquals(ExamRegistrationType.WALK_IN, policy.deriveCategory(at(LocalDateTime.now().minusHours(2)), now),
                "a past anchor re-derives the walk-in category (清约/同锚 edits)");
    }

    @Test
    void aNowAnchorDerivesWalkIn() {
        // strictly-future means AFTER now — an equal instant is not a booking
        Date now = at(LocalDateTime.now());
        assertEquals(ExamRegistrationType.WALK_IN, policy.deriveCategory(now, now),
                "a now anchor is a walk-in (non-future)");
    }

    @Test
    void aFutureAnchorDerivesPreRegistered() {
        Date now = at(LocalDateTime.now());
        assertEquals(ExamRegistrationType.PRE_REGISTERED, policy.deriveCategory(at(LocalDateTime.now().plusHours(2)), now),
                "a strictly-future anchor derives the pre-registered category");
    }
}
