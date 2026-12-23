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
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Decorator that automatically calls connect() to underlying connection when ensureSent() is called on an unopened
 * connection. Otherwise passes calls through to delegate
 */
public class AutoConnectableRelpConnection implements IManagedRelpConnection {

    private final IManagedRelpConnection relpConnection;
    private final AtomicBoolean isConnected;

    public AutoConnectableRelpConnection(final IManagedRelpConnection relpConnection) {
        this.relpConnection = relpConnection;
        this.isConnected = new AtomicBoolean(false);
    }

    @Override
    public long ensureSent(final RelpBatch relpBatch) throws RelpCommitException {
        if (!isConnected.get()) {
            try {
                connect();
            }
            catch (RelpConnectionException relpConnectionException) {
                throw new RelpCommitException("Automatic connection failed while attempting to commit a relpBatch!");
            }
        }
        return relpConnection.ensureSent(relpBatch);
    }

    @Override
    public long ensureSent(final byte[] bytes) throws RelpCommitException {
        final RelpBatch relpBatch = new RelpBatch();
        relpBatch.insert(bytes);
        return ensureSent(relpBatch);
    }

    @Override
    public long connect() throws RelpConnectionException {
        long rv = relpConnection.connect();
        isConnected.set(true);
        return rv;
    }

    @Override
    public void close() throws IOException {
        isConnected.set(false);
        relpConnection.close();
    }

    @Override
    public void tearDown() {
        isConnected.set(false);
        relpConnection.tearDown();
    }

    @Override
    public boolean isStub() {
        return relpConnection.isStub();
    }

}
