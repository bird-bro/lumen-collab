package org.birdbro.lumen.core.exam.service.support;

import java.util.Date;

import org.birdbro.lumen.core.exam.entity.ExamRegistrationType;
import org.springframework.stereotype.Component;

/**
 * The entry-category derivation policy (us-order-edit-sev task 1.3, design D1; spec
 * exam-workflow-kernel "Order Amendment"): the create branches stamp
 * {@code registrationType} SERVER-SIDE from the branch's {@code bookingTime} shape -
 * the walk-in branch (NULL anchor) stamps WALK_IN, the pre-registration branch
 * (strictly-future anchor, past times already guarded) stamps PRE_REGISTERED. This
 * stateless collaborator (service/support, no HTTP surface - the
 * {@code PreRegistrationPolicy} precedent) gives that derivation its single home so
 * the amendment's re-derivation INVOKES the same rule instead of re-copying it: the
 * FINAL {@code booking_time} after the amendment re-derives the category the same way
 * the create branch stamped it.
 *
 * <p>A past non-null anchor has no outcome here because it is unreachable through the
 * composed flows - the host's pre-registration validator refuses it
 * (预登记时间不能早于当前时间) BEFORE the kernel is reached; the branch dichotomy
 * below is exactly the create path's two stamp points.</p>
 *
 * <p>The lumen-us host's create path still carries its own inline stamps ({@code
 * RegistrationOrderServiceImpl}'s two branch stamp points - the never-modify rule
 * keeps them); the amendment path (us-order-edit-sev batch 2) adopts this policy
 * through the kernel amendment service - there the single home becomes real for the
 * amend surface.</p>
 *
 * @author birdbro
 */
@Component
public class EntryCategoryPolicy {

    /**
     * Derives the entry category from the booking-time shape (design D1).
     *
     * @param bookingTime the FINAL slot anchor; {@code null} = 现场单 (清约 included)
     * @return WALK_IN for a NULL anchor, PRE_REGISTERED otherwise (strictly-future
     *         through the composed flows - past anchors are refused host-side first)
     * @deprecated superseded by the 2026-12-01 fixed-anchor ruling
     *             (us-walkin-exam-anchor): past anchors are the walk-in NORM now, so
     *             the derivation keys on future-ness - use
     *             {@link #deriveCategory(Date, Date)}; this shape form has no caller
     *             left and answers only the NULL dichotomy
     */
    @Deprecated
    public ExamRegistrationType deriveCategory(Date bookingTime) {
        return bookingTime == null ? ExamRegistrationType.WALK_IN : ExamRegistrationType.PRE_REGISTERED;
    }

    /**
     * Derives the entry category from the anchor's future-ness against a reference
     * now (us-walkin-exam-anchor design D4 - CONVERGENCE with the create rule the
     * kernel spec "Pre-Registration Support" already states: "a NULL/now/past
     * booking_time is a 现场单 and a future slot is a 预登记"). The fixed-anchor world
     * makes past anchors the walk-in NORM (the walk-in branch stamps the registration
     * moment; 清约 re-stamps {@code create_time}), so the NULL-shape dichotomy can no
     * longer answer the amendment's re-derivation.
     *
     * @param bookingTime the FINAL slot anchor; NULL/past/now are all non-future
     * @param now         the reference instant (JVM now is fine - a second-level skew
     *                    cannot flip a category)
     * @return WALK_IN for every non-future anchor, PRE_REGISTERED for a
     *         strictly-future one
     */
    public ExamRegistrationType deriveCategory(Date bookingTime, Date now) {
        return bookingTime != null && now != null && bookingTime.after(now)
                ? ExamRegistrationType.PRE_REGISTERED
                : ExamRegistrationType.WALK_IN;
    }
}
