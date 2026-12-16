package com.nanya.etablissement.core.notify;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.UUID;

/** Puts notifications in people's in-app inbox. Any module can call it. */
@Service
@RequiredArgsConstructor
public class Inbox {

    private final InboxRepository items;

    @Transactional(propagation = Propagation.REQUIRED)
    public void send(UUID accountId, String type, String title, String message, String link) {
        send(accountId, type, title, message, link, null);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void send(UUID accountId, String type, String title, String message, String link, UUID establishmentId) {
        if (accountId == null) {
            return;
        }
        InboxItem i = new InboxItem();
        i.setAccountId(accountId);
        i.setType(type);
        i.setTitle(cut(title, 255));
        i.setMessage(cut(message, 2000));
        i.setLink(link);
        i.setEstablishmentId(establishmentId);
        items.save(i);
    }

    @Transactional
    public int sendAll(Collection<UUID> accounts, String type, String title, String message, String link, UUID establishmentId) {
        accounts.stream().distinct().forEach(a -> send(a, type, title, message, link, establishmentId));
        return (int) accounts.stream().distinct().count();
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
