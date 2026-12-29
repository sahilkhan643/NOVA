package com.nova.social.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.social.dto.SharedProductRequest;
import com.nova.social.dto.SocialGroupCreateRequest;
import com.nova.social.dto.SocialGroupDetailResponse;
import com.nova.social.dto.SocialGroupMemberResponse;
import com.nova.social.dto.SocialGroupResponse;
import com.nova.social.dto.SocialInviteResponse;
import com.nova.social.dto.SocialMessageRequest;
import com.nova.social.dto.SocialMessageReportAdminResponse;
import com.nova.social.dto.SocialMessageReportReceipt;
import com.nova.social.dto.SocialMessageReportRequest;
import com.nova.social.dto.SocialMessageResponse;
import com.nova.social.dto.SharedProductResponse;
import com.nova.social.entity.SharedProduct;
import com.nova.social.entity.SocialGroup;
import com.nova.social.entity.SocialGroupInvite;
import com.nova.social.entity.SocialGroupMember;
import com.nova.social.entity.SocialGroupMessage;
import com.nova.social.entity.SocialMessageReport;
import com.nova.social.repository.SharedProductRepository;
import com.nova.social.repository.SocialGroupInviteRepository;
import com.nova.social.repository.SocialGroupMemberRepository;
import com.nova.social.repository.SocialGroupMessageRepository;
import com.nova.social.repository.SocialGroupRepository;
import com.nova.social.repository.SocialMessageReportRepository;
import com.nova.social.repository.SocialUserBlockRepository;
import com.nova.notifications.service.NotificationService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class SocialShoppingService {
    private static final int MAX_GROUP_MEMBERS = 100;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SocialGroupRepository groups;
    private final SocialGroupMemberRepository members;
    private final SocialGroupInviteRepository invites;
    private final SocialGroupMessageRepository messages;
    private final SharedProductRepository sharedProducts;
    private final UserAccountRepository users;
    private final ProductRepository products;
    private final NotificationService notifications;
    private final SocialMessageReportRepository messageReports;
    private final SocialUserBlockRepository userBlocks;
    private final SocialMessageRateLimiter messageRateLimiter;

    public SocialShoppingService(SocialGroupRepository groups, SocialGroupMemberRepository members,
                                 SocialGroupInviteRepository invites, SocialGroupMessageRepository messages,
                                 SharedProductRepository sharedProducts, UserAccountRepository users,
                                 ProductRepository products, NotificationService notifications,
                                 SocialMessageReportRepository messageReports, SocialUserBlockRepository userBlocks,
                                 SocialMessageRateLimiter messageRateLimiter) {
        this.groups = groups;
        this.members = members;
        this.invites = invites;
        this.messages = messages;
        this.sharedProducts = sharedProducts;
        this.users = users;
        this.products = products;
        this.notifications = notifications;
        this.messageReports = messageReports;
        this.userBlocks = userBlocks;
        this.messageRateLimiter = messageRateLimiter;
    }

    public SocialGroupResponse createGroup(Long userId, SocialGroupCreateRequest request) {
        UserAccount user = requireUser(userId);
        SocialGroup group = groups.save(new SocialGroup(user, request.name().strip()));
        members.save(new SocialGroupMember(group, user, "OWNER"));
        return SocialGroupResponse.from(group, true, 1);
    }

    @Transactional(readOnly = true)
    public List<SocialGroupResponse> listGroups(Long userId) {
        return members.findAllByUser_IdOrderByJoinedAtDesc(userId).stream()
                .map(SocialGroupMember::getGroup)
                .filter(group -> !group.isArchived())
                .map(group -> SocialGroupResponse.from(group, group.getOwner().getId().equals(userId), members.countByGroup_Id(group.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public SocialGroupDetailResponse getGroup(Long userId, Long groupId) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        List<SocialGroupMemberResponse> groupMembers = members.findAllByGroup_IdOrderByJoinedAtAsc(groupId).stream()
                .map(SocialGroupMemberResponse::from).toList();
        List<SharedProductResponse> productList = sharedProducts.findTop100ByGroup_IdOrderByCreatedAtDesc(groupId).stream()
                .map(SharedProductResponse::from).toList();
        List<Long> blockedIds = blockedUsers(userId);
        Set<Long> blocked = Set.copyOf(blockedIds);
        List<SocialMessageResponse> messageList = messages.findTop100ByGroup_IdAndDeletedAtIsNullOrderByCreatedAtDesc(groupId).stream()
                .filter(message -> !blocked.contains(message.getSender().getId()))
                .map(SocialMessageResponse::from).toList();
        SocialGroupResponse summary = SocialGroupResponse.from(group, group.getOwner().getId().equals(userId), groupMembers.size());
        boolean notificationsEnabled = members.findByGroup_IdAndUser_Id(groupId, userId)
                .map(SocialGroupMember::isNotificationPreference).orElse(true);
        return new SocialGroupDetailResponse(summary, groupMembers, productList, messageList, notificationsEnabled, blockedIds);
    }

    public SocialInviteResponse createInvite(Long userId, Long groupId, int expiresInDays) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        if (!group.getOwner().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the group owner can create invitations");
        }
        if (members.countByGroup_Id(groupId) >= MAX_GROUP_MEMBERS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This group has reached its member limit");
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = Instant.now().plus(expiresInDays, ChronoUnit.DAYS);
        SocialGroupInvite invite = invites.save(new SocialGroupInvite(group, hashToken(token), requireUser(userId), expiresAt));
        return new SocialInviteResponse(invite.getId(), token, expiresAt);
    }

    public SocialGroupResponse acceptInvite(Long userId, String token) {
        if (token == null || token.length() < 40 || token.length() > 64) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation is invalid or expired");
        }
        SocialGroupInvite invite = invites.findUsableForUpdate(hashToken(token))
                .filter(item -> item.isUsableAt(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation is invalid or expired"));
        SocialGroup group = invite.getGroup();
        if (group.isArchived()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation is invalid or expired");
        UserAccount user = requireUser(userId);
        if (!members.existsByGroup_IdAndUser_Id(group.getId(), userId)) {
            if (members.countByGroup_Id(group.getId()) >= MAX_GROUP_MEMBERS) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This group has reached its member limit");
            }
            members.save(new SocialGroupMember(group, user, "MEMBER"));
            notifyGroupMembers(group, userId, "SOCIAL_MEMBER", "A friend joined your group",
                    user.getDisplayName() + " joined “" + group.getName() + "”.");
        }
        invite.accept(Instant.now());
        return SocialGroupResponse.from(group, group.getOwner().getId().equals(userId), members.countByGroup_Id(group.getId()));
    }

    public SocialMessageResponse sendMessage(Long userId, Long groupId, SocialMessageRequest request) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        messageRateLimiter.consume(userId);
        Product product = request.productId() == null ? null : products.findById(request.productId()).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        SocialGroupMessage saved = messages.save(new SocialGroupMessage(group, requireUser(userId), request.message().strip(), product));
        notifyGroupMembers(group, userId, "SOCIAL_MESSAGE", "New group discussion",
                "There is a new message in “" + group.getName() + "”. Open the group to read it.");
        return SocialMessageResponse.from(saved);
    }

    public SharedProductResponse shareProduct(Long userId, Long groupId, SharedProductRequest request) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        Product product = products.findById(request.productId()).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (sharedProducts.existsByGroup_IdAndProduct_Id(groupId, product.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This product is already on the group's list");
        }
        SharedProduct saved = sharedProducts.save(new SharedProduct(group, product, requireUser(userId), cleanOptional(request.note())));
        notifyGroupMembers(group, userId, "SOCIAL_PRODUCT", "A product was shared",
                product.getName() + " was added to “" + group.getName() + "”.");
        return SharedProductResponse.from(saved);
    }

    public boolean setNotificationPreference(Long userId, Long groupId, boolean enabled) {
        requireMemberGroup(groupId, userId);
        SocialGroupMember member = members.findByGroup_IdAndUser_Id(groupId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
        member.setNotificationPreference(enabled);
        return enabled;
    }

    public void removeSharedProduct(Long userId, Long groupId, Long productId) {
        requireMemberGroup(groupId, userId);
        sharedProducts.deleteByGroup_IdAndProduct_Id(groupId, productId);
    }

    public void leaveGroup(Long userId, Long groupId) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        if (group.getOwner().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The group owner must delete the group or transfer ownership before leaving");
        }
        members.findByGroup_IdAndUser_Id(groupId, userId).ifPresent(members::delete);
    }

    public void removeMember(Long ownerId, Long groupId, Long memberId) {
        SocialGroup group = requireMemberGroup(groupId, ownerId);
        if (!group.getOwner().getId().equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the group owner can remove members");
        }
        if (group.getOwner().getId().equals(memberId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The owner cannot be removed from the group");
        }
        members.findByGroup_IdAndUser_Id(groupId, memberId).ifPresent(members::delete);
    }

    public void revokeInvite(Long ownerId, Long groupId, Long inviteId) {
        SocialGroup group = requireMemberGroup(groupId, ownerId);
        if (!group.getOwner().getId().equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the group owner can revoke invitations");
        }
        SocialGroupInvite invite = invites.findByIdAndGroup_Id(inviteId, groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        if (invite.isAccepted()) throw new ResponseStatusException(HttpStatus.CONFLICT, "An accepted invitation cannot be revoked");
        invite.revoke(Instant.now());
    }

    public void deleteGroup(Long userId, Long groupId) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        if (!group.getOwner().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the group owner can delete this group");
        }
        groups.delete(group);
    }

    private SocialGroup requireMemberGroup(Long groupId, Long userId) {
        if (!members.existsByGroup_IdAndUser_Id(groupId, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found");
        }
        return groups.findById(groupId).filter(group -> !group.isArchived())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
    }

    private UserAccount requireUser(Long userId) {
        return users.findById(userId).filter(user -> "ACTIVE".equals(user.getStatus()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }

    private String cleanOptional(String value) {
        if (value == null || value.isBlank()) return null;
        return value.strip();
    }

    private void notifyGroupMembers(SocialGroup group, Long actorId, String type, String title, String body) {
        members.findAllByGroup_IdOrderByJoinedAtAsc(group.getId()).stream()
                .filter(member -> !member.getUser().getId().equals(actorId))
                .filter(SocialGroupMember::isNotificationPreference)
                .filter(member -> !userBlocks.existsByBlocker_IdAndBlocked_Id(actorId, member.getUser().getId())
                        && !userBlocks.existsByBlocker_IdAndBlocked_Id(member.getUser().getId(), actorId))
                .forEach(member -> notifications.publish(member.getUser(), type, title, body));
    }

    public List<Long> blockUser(Long userId, Long blockedUserId) {
        if (userId.equals(blockedUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot block your own account");
        }
        UserAccount blocker = requireUser(userId);
        UserAccount blocked = requireUser(blockedUserId);
        if (!userBlocks.existsByBlocker_IdAndBlocked_Id(userId, blockedUserId)) {
            userBlocks.save(new com.nova.social.entity.SocialUserBlock(blocker, blocked));
        }
        return blockedUsers(userId);
    }

    public List<Long> unblockUser(Long userId, Long blockedUserId) {
        userBlocks.findByBlocker_IdAndBlocked_Id(userId, blockedUserId).ifPresent(userBlocks::delete);
        return blockedUsers(userId);
    }

    @Transactional(readOnly = true)
    public List<Long> blockedUsers(Long userId) {
        return userBlocks.findAllByBlocker_IdOrderByIdDesc(userId).stream()
                .map(block -> block.getBlocked().getId()).toList();
    }

    public SocialMessageReportReceipt reportMessage(Long userId, Long groupId, Long messageId,
                                                     SocialMessageReportRequest request) {
        SocialGroup group = requireMemberGroup(groupId, userId);
        SocialGroupMessage message = messages.findByIdAndGroup_IdAndDeletedAtIsNull(messageId, groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group message not found"));
        if (message.getSender().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot report your own message");
        }
        if (messageReports.findByMessage_IdAndReporter_Id(messageId, userId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reported this message");
        }
        return SocialMessageReportReceipt.from(messageReports.save(new SocialMessageReport(group, message,
                requireUser(userId), request.reason(), request.details())));
    }

    @Transactional(readOnly = true)
    public List<SocialMessageReportAdminResponse> pendingMessageReports() {
        return messageReports.findTop100ByStatusOrderByCreatedAtAsc("PENDING").stream()
                .map(SocialMessageReportAdminResponse::from).toList();
    }

    public SocialMessageReportAdminResponse moderateMessageReport(Long reportId, String decision) {
        String normalized = decision == null ? "" : decision.strip().toUpperCase(java.util.Locale.ROOT);
        if (!normalized.equals("DISMISS") && !normalized.equals("REMOVE_MESSAGE")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be DISMISS or REMOVE_MESSAGE");
        }
        SocialMessageReport report = messageReports.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Social message report not found"));
        if (!"PENDING".equals(report.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This report has already been handled");
        }
        if (normalized.equals("DISMISS")) {
            report.setStatus("DISMISSED");
        } else {
            report.setStatus("MESSAGE_REMOVED");
            report.getMessage().remove(Instant.now());
        }
        return SocialMessageReportAdminResponse.from(report);
    }
}
