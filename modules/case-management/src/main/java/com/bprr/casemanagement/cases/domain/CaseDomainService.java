package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.BusinessRuleException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Business rules that do not belong to a single entity. Pure logic: no persistence, no Spring.
 */
public class CaseDomainService {

    private final int maxHierarchyDepth;

    public CaseDomainService(int maxHierarchyDepth) {
        this.maxHierarchyDepth = maxHierarchyDepth;
    }

    public int maxHierarchyDepth() {
        return maxHierarchyDepth;
    }

    /**
     * Checks that {@code childId} may be placed under {@code parentId}.
     *
     * @param parentAncestors ids from the new parent's parent up to the root
     * @param childSubtreeHeight levels in the child's own subtree (1 = no children)
     */
    public void validateNewParent(long parentId, long childId, List<Long> parentAncestors, int childSubtreeHeight) {
        if (parentId == childId) {
            throw new BusinessRuleException("A case cannot be its own parent.");
        }
        if (parentAncestors.contains(childId)) {
            throw new BusinessRuleException(
                    "Case %d is an ancestor of case %d; linking them would create a cycle.".formatted(childId, parentId));
        }
        int parentDepth = parentAncestors.size() + 1; // the root has depth 1
        if (parentDepth + childSubtreeHeight > maxHierarchyDepth) {
            throw new BusinessRuleException("Case hierarchies may be at most %d levels deep.".formatted(maxHierarchyDepth));
        }
    }

    /**
     * Picks the member who should get a case: available, has the skill, and has the fewest open cases.
     * Ties go to the alphabetically first username, so the choice is predictable.
     */
    public Optional<TeamMember> pickAssignee(List<TeamMember> members, String requiredSkill,
                                             Map<String, Long> openCasesByUser) {
        return members.stream()
                .filter(TeamMember::isAvailable)
                .filter(m -> m.hasSkill(requiredSkill))
                .min(Comparator.<TeamMember>comparingLong(m -> openCasesByUser.getOrDefault(m.getUsername(), 0L))
                        .thenComparing(TeamMember::getUsername));
    }
}
