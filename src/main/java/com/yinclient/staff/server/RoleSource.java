package com.yinclient.staff.server;

import com.yinclient.staff.common.Role;

import java.io.IOException;

/** De onde vem o cargo em vigor de um membro. */
interface RoleSource {

    Role roleOf(Account account) throws IOException;

    /** Cargo definido no console, quando o Discord não está configurado. */
    RoleSource CONSOLE = new RoleSource() {
        @Override
        public Role roleOf(Account account) {
            return account.role;
        }
    };
}
