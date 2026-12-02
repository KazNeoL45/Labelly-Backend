package com.labelly.web;

import com.labelly.config.AppProperties;
import com.labelly.domain.Contact;
import com.labelly.service.ContactService;
import com.labelly.util.PhoneUtil;
import com.labelly.web.Dtos.ContactView;
import com.labelly.web.Dtos.CreateContactRequest;
import com.labelly.web.Dtos.LookupResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private final ContactService contacts;
    private final AppProperties props;

    public ContactController(ContactService contacts, AppProperties props) {
        this.contacts = contacts;
        this.props = props;
    }

    @GetMapping("/lookup")
    public LookupResponse lookup(@RequestParam String name) {
        return contacts.find(name)
                .map(c -> new LookupResponse(true, c.getName(), c.getPhone()))
                .orElse(new LookupResponse(false, null, null));
    }

    @GetMapping
    public List<ContactView> list(@RequestParam(required = false) String query) {
        return contacts.list(query).stream().map(this::toView).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContactView create(@Valid @RequestBody CreateContactRequest request) {
        return toView(contacts.save(request.name(), request.phone()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable long id) {
        contacts.delete(id);
    }

    private ContactView toView(Contact contact) {
        Instant expiry = contact.getLastUsedAt().plus(Duration.ofDays(props.retention().contactDays()));
        return new ContactView(
                contact.getId(),
                contact.getName(),
                PhoneUtil.mask(contact.getPhone()),
                contact.getLastUsedAt(),
                daysLeft(expiry));
    }

    static int daysLeft(Instant expiry) {
        long hours = Duration.between(Instant.now(), expiry).toHours();
        return (int) Math.max(0, Math.ceil(hours / 24.0));
    }
}
