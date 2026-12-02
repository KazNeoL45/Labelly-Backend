package com.labelly.service;

import com.labelly.domain.Contact;
import com.labelly.repo.ContactRepository;
import com.labelly.util.NameUtil;
import com.labelly.util.PhoneUtil;
import com.labelly.web.ApiException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {

    private static final int LIST_LIMIT = 200;
    private static final int MAX_NAME_LENGTH = 120;

    private final ContactRepository contacts;

    public ContactService(ContactRepository contacts) {
        this.contacts = contacts;
    }

    @Transactional(readOnly = true)
    public Optional<Contact> find(String name) {
        String key = NameUtil.key(name);
        if (key.isBlank()) {
            return Optional.empty();
        }
        return contacts.findByNameKey(key);
    }

    @Transactional
    public void touch(String name) {
        find(name).ifPresent(contact -> {
            contact.touch();
            contacts.save(contact);
        });
    }

    @Transactional
    public Contact save(String rawName, String rawPhone) {
        String name = NameUtil.collapseSpaces(rawName);
        if (name.isEmpty() || NameUtil.key(name).isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "A valid name is required.");
        }
        String phone = PhoneUtil.normalizeMx(rawPhone).orElseThrow(() -> new ApiException(
                HttpStatus.UNPROCESSABLE_ENTITY, "Invalid phone number. Use a 10-digit Mexican number."));
        return remember(name, phone);
    }

    @Transactional
    public Contact remember(String name, String phone) {
        String key = NameUtil.key(name);
        Contact contact = contacts.findByNameKey(key).orElse(null);
        if (contact == null) {
            return contacts.save(new Contact(key, name, phone));
        }
        contact.update(name, phone);
        return contacts.save(contact);
    }

    @Transactional(readOnly = true)
    public List<Contact> list(String query) {
        String needle = query == null ? "" : NameUtil.stripAccents(query).toLowerCase(Locale.ROOT).trim();
        return contacts.findAll(Sort.by(Sort.Direction.DESC, "lastUsedAt")).stream()
                .filter(c -> needle.isEmpty()
                        || NameUtil.stripAccents(c.getName()).toLowerCase(Locale.ROOT).contains(needle))
                .limit(LIST_LIMIT)
                .toList();
    }

    @Transactional
    public void delete(long id) {
        contacts.deleteById(id);
    }
}
