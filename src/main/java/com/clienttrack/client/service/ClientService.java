package com.clienttrack.client.service;

import com.clienttrack.activity.entity.ActivityType;
import com.clienttrack.activity.entity.ClientActivityLog;
import com.clienttrack.activity.repository.ClientActivityLogRepository;
import com.clienttrack.client.dto.ActivityResponse;
import com.clienttrack.client.dto.ClientRequest;
import com.clienttrack.client.dto.ClientResponse;
import com.clienttrack.client.dto.ClientSummary;
import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.common.exception.ApiException;
import com.clienttrack.common.exception.BusinessRuleException;
import com.clienttrack.common.exception.ResourceNotFoundException;
import com.clienttrack.common.storage.ImageType;
import com.clienttrack.common.storage.StorageService;
import com.clienttrack.payment.repository.PaymentRepository;
import com.clienttrack.payment.service.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

@Service
@Transactional
public class ClientService {

    private static final Set<String> SORTABLE =
            Set.of("clientCode", "fullName", "agreedAmount", "registrationDate", "createdAt");

    public record Image(byte[] content, String mediaType) {
    }

    private final ClientRepository clients;
    private final PaymentRepository payments;
    private final ClientActivityLogRepository activity;
    private final StorageService storage;

    public ClientService(ClientRepository clients, PaymentRepository payments,
                         ClientActivityLogRepository activity, StorageService storage) {
        this.clients = clients;
        this.payments = payments;
        this.activity = activity;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public Page<ClientResponse> list(String q, PaymentStatus status, boolean archived, LocalDate from,
                                     LocalDate to, int page, int size, String sort, boolean ascending) {
        Sort order = Sort.by(ascending ? Sort.Direction.ASC : Sort.Direction.DESC,
                        SORTABLE.contains(sort) ? sort : "createdAt")
                .and(Sort.by(Sort.Direction.DESC, "id"));
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), order);
        // One total query per row; pages are capped at 100.
        return clients.findAll(ClientSpecs.matching(q, status, archived, from, to), pageable).map(this::respond);
    }

    @Transactional(readOnly = true)
    public ClientResponse get(Long id) {
        return respond(find(id));
    }

    @Transactional(readOnly = true)
    public ClientSummary summary(Long id) {
        ClientResponse c = get(id);
        PaymentRepository.EntryStats stats = payments.entryStats(id);
        return new ClientSummary(c.agreedAmount(), c.received(), c.remaining(), c.percentage(), c.status(),
                stats.count(), stats.lastDate());
    }

    @Transactional(readOnly = true)
    public Page<ActivityResponse> timeline(Long id, int page, int size) {
        find(id);
        return activity.findByClientIdOrderByCreatedAtDesc(id,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100))).map(ActivityResponse::from);
    }

    public ClientResponse create(ClientRequest request) {
        Client client = new Client();
        apply(client, request);
        clients.saveAndFlush(client);
        client.assignCode();
        log(client, ActivityType.CLIENT_CREATED, "Client created");
        clients.flush();
        return respond(client);
    }

    public ClientResponse update(Long id, ClientRequest request) {
        Client client = lock(id);
        if (request.version() == null || request.version() != client.getVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA",
                    "This record changed since you opened it. Reload and try again.");
        }
        BigDecimal received = payments.sumValidAmount(id);
        if (request.agreedAmount().compareTo(received) < 0) {
            throw new BusinessRuleException("AGREED_BELOW_RECEIVED",
                    "Agreed amount cannot be less than the " + received.toPlainString() + " already received");
        }
        BigDecimal before = client.getAgreedAmount();
        apply(client, request);
        log(client, ActivityType.CLIENT_UPDATED, before.compareTo(request.agreedAmount()) == 0
                ? "Client information updated"
                : "Client updated; agreed amount changed from " + before.toPlainString()
                        + " to " + request.agreedAmount().toPlainString());
        clients.flush();
        return respond(client);
    }

    public ClientResponse setArchived(Long id, boolean archived) {
        Client client = lock(id);
        if (client.isArchived() != archived) {
            client.setArchived(archived);
            log(client, archived ? ActivityType.CLIENT_ARCHIVED : ActivityType.CLIENT_UPDATED,
                    archived ? "Client archived" : "Client restored from archive");
            clients.flush();
        }
        return respond(client);
    }

    public ClientResponse setImage(Long id, byte[] content) {
        Client client = lock(id);
        ImageType type = ImageType.detect(content).orElseThrow(() ->
                new BusinessRuleException("INVALID_IMAGE", "Upload a JPG, PNG or WEBP image"));
        String old = client.getProfileImage();
        String key = storage.store("profiles", type.extension, content);
        // Keep the old file until the new one is committed; drop the new one on rollback.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) storage.delete(key);
                else if (old != null) storage.delete(old);
            }
        });
        client.setProfileImage(key);
        log(client, ActivityType.PROFILE_IMAGE_UPLOADED, "Profile image uploaded");
        clients.flush();
        return respond(client);
    }

    @Transactional(readOnly = true)
    public Image image(Long id) {
        String key = find(id).getProfileImage();
        if (key == null) throw new ResourceNotFoundException("Profile image for client", id);
        return new Image(storage.load(key), ImageType.ofKey(key).orElseThrow().mediaType);
    }

    private Client find(Long id) {
        return clients.findById(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }

    private Client lock(Long id) {
        return clients.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }

    private ClientResponse respond(Client client) {
        return ClientResponse.from(client, payments.sumValidAmount(client.getId()));
    }

    private void log(Client client, ActivityType type, String description) {
        activity.save(new ClientActivityLog(client, type, description));
    }

    private static void apply(Client c, ClientRequest r) {
        c.setFullName(r.fullName().trim());
        c.setEmail(clean(r.email()));
        c.setPhone(r.phone().trim());
        c.setAlternatePhone(clean(r.alternatePhone()));
        c.setCompanyName(clean(r.companyName()));
        c.setBusinessType(clean(r.businessType()));
        c.setAddress(clean(r.address()));
        c.setCity(clean(r.city()));
        c.setState(clean(r.state()));
        c.setCountry(clean(r.country()));
        c.setPincode(clean(r.pincode()));
        c.setRegistrationDate(r.registrationDate());
        c.setAgreedAmount(r.agreedAmount().setScale(2));
        c.setDescription(clean(r.description()));
        c.setNotes(clean(r.notes()));
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
