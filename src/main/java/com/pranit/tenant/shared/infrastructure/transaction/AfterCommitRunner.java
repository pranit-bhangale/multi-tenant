package com.pranit.tenant.shared.infrastructure.transaction;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;

/**
 * Executes side-effect actions (such as domain events, emails, and cache updates)
 * strictly after the active transaction commits, or immediately when no transaction
 * synchronization is active.
 */
public final class AfterCommitRunner {

    private AfterCommitRunner() {
    }

    /**
     * Registers {@code action} to run {@code afterCommit()} if a transaction is active,
     * otherwise runs it immediately.
     *
     * @param action callback to execute safely after commit
     */
    public static void runAfterCommit(final Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
