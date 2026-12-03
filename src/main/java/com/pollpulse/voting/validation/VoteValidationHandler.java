package com.pollpulse.voting.validation;

/**
 * One link of the vote-validation chain.
 *
 * <p>Chain of Responsibility fits because every rule is independent: a handler only
 * knows its own check and where to pass the context next. Each rule can be tested
 * and changed alone, and the order of the links lives in {@link VoteValidationChain}.
 */
public abstract class VoteValidationHandler {

    private VoteValidationHandler next;

    /** Links the next handler and returns it, so the chain can be built fluently. */
    public VoteValidationHandler setNext(VoteValidationHandler next) {
        this.next = next;
        return next;
    }

    /** Runs this rule, then hands the same context to the next link. */
    public final void handle(VoteContext context) {
        check(context);
        if (next != null) {
            next.handle(context);
        }
    }

    /** Throws the rule's exception when the context breaks it. */
    protected abstract void check(VoteContext context);
}
