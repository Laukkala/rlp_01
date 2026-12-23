/*
* Teragrep Reliable Event Logging Protocol (RELP) Library for Java
* Copyright (C) 2021-2026 Suomen Kanuuna Oy
*
* Licensed under the Apache License, Version 2.0 (the "License");
* you may not use this file except in compliance with the License.
* You may obtain a copy of the License at
*
* http://www.apache.org/licenses/LICENSE-2.0
*
* Unless required by applicable law or agreed to in writing, software
* distributed under the License is distributed on an "AS IS" BASIS,
* WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
* See the License for the specific language governing permissions and
* limitations under the License.
*/
package com.teragrep.rlp_01.client;

import com.teragrep.rlp_01.RelpBatch;
import com.teragrep.rlp_01.exceptions.RelpCommitException;
import com.teragrep.rlp_01.exceptions.RelpConnectionException;

import java.io.IOException;

public class RetryableRelpConnection implements IManagedRelpConnection {

    private final IManagedRelpConnection relpConnection;
    private final long maxConnectionAttempts;
    private final long maxCommitAttempts;
    private final int reconnectInterval;

    public RetryableRelpConnection(
            final IManagedRelpConnection relpConnection,
            final long maxConnectionAttempts,
            final long maxCommitAttempts,
            final int reconnectInterval
    ) {
        this.relpConnection = relpConnection;
        this.maxConnectionAttempts = maxConnectionAttempts;
        this.maxCommitAttempts = maxCommitAttempts;
        this.reconnectInterval = reconnectInterval;
    }

    @Override
    public void close() throws IOException {
        relpConnection.close();
    }

    @Override
    public boolean isStub() {
        return relpConnection.isStub();
    }

    @Override
    public long ensureSent(final RelpBatch relpBatch) throws RelpCommitException {
        boolean sent = false;
        long commitAttempts = 0;
        while (!sent) {
            if (commitAttempts >= maxCommitAttempts) {
                throw new RelpCommitException("Failed to commit after " + commitAttempts + " attempts!");
            }
            try {
                relpConnection.ensureSent(relpBatch);
                sent = true;
            }
            catch (RelpCommitException commitException) {
                relpBatch.retryAllFailed();
                tearDown();
                try {
                    connect();
                }
                catch (RelpConnectionException connectionException) {
                    throw new RelpCommitException("Failed to reconnect after a failed commit!");
                }
            }
            finally {
                commitAttempts++;
            }
        }
        return commitAttempts;
    }

    @Override
    public long ensureSent(final byte[] bytes) throws RelpCommitException {
        final RelpBatch relpBatch = new RelpBatch();
        relpBatch.insert(bytes);
        return ensureSent(relpBatch);
    }

    @Override
    public long connect() throws RelpConnectionException {
        boolean connected = false;
        long connectionAttempts = 0;
        while (!connected) {
            if (connectionAttempts >= maxConnectionAttempts) {
                throw new RelpConnectionException("Failed to connect after " + connectionAttempts + " attempts!");
            }
            try {
                connectionAttempts++;
                relpConnection.connect();
                connected = true;
            }
            catch (RelpConnectionException connectionException) {
                try {
                    Thread.sleep(reconnectInterval);
                }
                catch (InterruptedException interruptedExceptione) {
                    System.err.println("Reconnection timer interrupted, reconnecting now");
                    // ignored as connection will be retried
                }
            }
        }
        return connectionAttempts;
    }

    @Override
    public void tearDown() {
        relpConnection.tearDown();
    }
}
