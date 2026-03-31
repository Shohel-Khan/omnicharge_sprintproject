package com.lpu.notification_service;

import com.lpu.notification_service.dto.NotificationDtos;
import com.lpu.notification_service.entity.Notification;
import com.lpu.notification_service.repository.NotificationRepository;
import com.lpu.notification_service.service.NotificationService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class NotificationServiceTest {
	@Mock private NotificationRepository notificationRepository;
	@InjectMocks private NotificationService notificationService;

	private Notification smsNotif;
	private Notification emailNotif;
	private Notification pushNotif;

	@BeforeEach
	void setUp() {
		smsNotif = new Notification();
		smsNotif.setId(1L);
		smsNotif.setUserId(1L);
		smsNotif.setMobileNumber("9876543210");
		smsNotif.setMessage("Recharge Rs.199 successful");
		smsNotif.setType(Notification.NotificationType.SMS);
		smsNotif.setStatus(Notification.NotificationStatus.SENT);
		smsNotif.setReadStatus(false);
		smsNotif.setSentAt(LocalDateTime.now());

		emailNotif = new Notification();
		emailNotif.setId(2L);
		emailNotif.setUserId(1L);
		emailNotif.setMobileNumber("9876543210");
		emailNotif.setMessage("Payment confirmation");
		emailNotif.setType(Notification.NotificationType.EMAIL);
		emailNotif.setStatus(Notification.NotificationStatus.SENT);
		emailNotif.setReadStatus(false);
		emailNotif.setSentAt(LocalDateTime.now());

		pushNotif = new Notification();
		pushNotif.setId(3L);
		pushNotif.setUserId(2L);
		pushNotif.setMobileNumber("8888888888");
		pushNotif.setMessage("New plan available");
		pushNotif.setType(Notification.NotificationType.PUSH);
		pushNotif.setStatus(Notification.NotificationStatus.SENT);
		pushNotif.setReadStatus(true);
		pushNotif.setSentAt(LocalDateTime.now());
	}

	private NotificationDtos.NotificationRequest buildRequest(Long userId, String mobile, String msg, String type) {
		NotificationDtos.NotificationRequest req = new NotificationDtos.NotificationRequest();
		req.setUserId(userId);
		req.setMobileNumber(mobile);
		req.setMessage(msg);
		req.setType(type);
		return req;
	}

	// ═══════════════════════════════════════════════════════════════════
	// SEND NOTIFICATION TESTS (5 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("sendNotification: SMS type → saves and returns SENT status")
	void testSendNotification_sms() {
		NotificationDtos.NotificationRequest req = buildRequest(1L, "9876543210", "Recharge successful", "SMS");
		when(notificationRepository.save(any())).thenReturn(smsNotif);

		NotificationDtos.NotificationResponse r = notificationService.sendNotification(req);

		assertNotNull(r);
		assertEquals("SENT", r.getStatus());
		assertEquals("SMS", r.getType());
		assertEquals("9876543210", r.getMobileNumber());
		verify(notificationRepository).save(any(Notification.class));
	}

	@Test
	@DisplayName("sendNotification: EMAIL type → saves correctly")
	void testSendNotification_email() {
		NotificationDtos.NotificationRequest req = buildRequest(1L, "9876543210", "Payment confirmed", "EMAIL");
		when(notificationRepository.save(any())).thenReturn(emailNotif);

		NotificationDtos.NotificationResponse r = notificationService.sendNotification(req);

		assertEquals("EMAIL", r.getType());
		assertEquals("SENT", r.getStatus());
	}

	@Test
	@DisplayName("sendNotification: PUSH type → saves correctly")
	void testSendNotification_push() {
		NotificationDtos.NotificationRequest req = buildRequest(2L, "8888888888", "New plan", "PUSH");
		when(notificationRepository.save(any())).thenReturn(pushNotif);

		NotificationDtos.NotificationResponse r = notificationService.sendNotification(req);

		assertEquals("PUSH", r.getType());
	}

	@Test
	@DisplayName("sendNotification: invalid type → falls back to SMS")
	void testSendNotification_invalidTypeFallsBackToSMS() {
		NotificationDtos.NotificationRequest req = buildRequest(1L, "9876543210", "test", "UNKNOWN");
		when(notificationRepository.save(any())).thenReturn(smsNotif);

		NotificationDtos.NotificationResponse r = notificationService.sendNotification(req);

		assertNotNull(r);
		assertEquals("SENT", r.getStatus());
	}

	@Test
	@DisplayName("sendNotification: different user → saves correctly")
	void testSendNotification_differentUser() {
		NotificationDtos.NotificationRequest req = buildRequest(2L, "9111111111", "Airtel Rs.299 successful", "EMAIL");
		Notification n2 = new Notification();
		n2.setId(4L);
		n2.setUserId(2L);
		n2.setMobileNumber("9111111111");
		n2.setMessage("Airtel Rs.299 successful");
		n2.setType(Notification.NotificationType.EMAIL);
		n2.setStatus(Notification.NotificationStatus.SENT);
		n2.setReadStatus(false);
		n2.setSentAt(LocalDateTime.now());
		when(notificationRepository.save(any())).thenReturn(n2);

		NotificationDtos.NotificationResponse r = notificationService.sendNotification(req);

		assertEquals("9111111111", r.getMobileNumber());
		assertEquals("EMAIL", r.getType());
	}

	// ═══════════════════════════════════════════════════════════════════
	// GET BY USER TESTS (3 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("getByUser: returns notifications for user")
	void testGetByUser_returnsList() {
		when(notificationRepository.findByUserIdOrderBySentAtDesc(1L))
				.thenReturn(List.of(smsNotif, emailNotif));

		List<NotificationDtos.NotificationResponse> r = notificationService.getByUser(1L);

		assertEquals(2, r.size());
		assertEquals("9876543210", r.get(0).getMobileNumber());
	}

	@Test
	@DisplayName("getByUser: empty list for non-existent user")
	void testGetByUser_emptyList() {
		when(notificationRepository.findByUserIdOrderBySentAtDesc(99L)).thenReturn(List.of());
		assertEquals(0, notificationService.getByUser(99L).size());
	}

	@Test
	@DisplayName("getById: existing → returns notification")
	void testGetById_success() {
		when(notificationRepository.findById(1L)).thenReturn(Optional.of(smsNotif));

		NotificationDtos.NotificationResponse r = notificationService.getById(1L);

		assertEquals(1L, r.getId());
		assertEquals("SMS", r.getType());
	}

	// ═══════════════════════════════════════════════════════════════════
	// GET BY MOBILE TESTS (2 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("getByMobile: returns notifications for mobile")
	void testGetByMobile_returnsList() {
		when(notificationRepository.findByMobileNumberOrderBySentAtDesc("9876543210"))
				.thenReturn(List.of(smsNotif));

		List<NotificationDtos.NotificationResponse> r = notificationService.getByMobile("9876543210");

		assertEquals(1, r.size());
		assertEquals("SMS", r.get(0).getType());
	}

	@Test
	@DisplayName("getByMobile: empty list for unknown mobile")
	void testGetByMobile_emptyList() {
		when(notificationRepository.findByMobileNumberOrderBySentAtDesc("0000000000"))
				.thenReturn(List.of());
		assertEquals(0, notificationService.getByMobile("0000000000").size());
	}

	// ═══════════════════════════════════════════════════════════════════
	// GET BY TYPE / STATUS TESTS (4 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("getByType: SMS → returns SMS notifications")
	void testGetByType_sms() {
		when(notificationRepository.findByTypeOrderBySentAtDesc(Notification.NotificationType.SMS))
				.thenReturn(List.of(smsNotif));

		List<NotificationDtos.NotificationResponse> r = notificationService.getByType("SMS");

		assertEquals(1, r.size());
		assertEquals("SMS", r.get(0).getType());
	}

	@Test
	@DisplayName("getByType: invalid type → throws RuntimeException")
	void testGetByType_invalid_throws() {
		assertThrows(RuntimeException.class, () -> notificationService.getByType("INVALID"));
	}

	@Test
	@DisplayName("getByStatus: SENT → returns matching notifications")
	void testGetByStatus_success() {
		when(notificationRepository.findByStatusOrderBySentAtDesc(Notification.NotificationStatus.SENT))
				.thenReturn(List.of(smsNotif, emailNotif));

		List<NotificationDtos.NotificationResponse> r = notificationService.getByStatus("SENT");

		assertEquals(2, r.size());
	}

	@Test
	@DisplayName("getByStatus: invalid status → throws RuntimeException")
	void testGetByStatus_invalid_throws() {
		assertThrows(RuntimeException.class, () -> notificationService.getByStatus("INVALID_STATUS"));
	}

	// ═══════════════════════════════════════════════════════════════════
	// READ STATUS TESTS (4 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("markAsRead: updates read status to true")
	void testMarkAsRead_success() {
		Notification readNotif = new Notification();
		readNotif.setId(1L);
		readNotif.setUserId(1L);
		readNotif.setMobileNumber("9876543210");
		readNotif.setMessage("Recharge Rs.199 successful");
		readNotif.setType(Notification.NotificationType.SMS);
		readNotif.setStatus(Notification.NotificationStatus.SENT);
		readNotif.setReadStatus(true);
		readNotif.setSentAt(LocalDateTime.now());
		when(notificationRepository.findById(1L)).thenReturn(Optional.of(smsNotif));
		when(notificationRepository.save(any())).thenReturn(readNotif);

		NotificationDtos.NotificationResponse r = notificationService.markAsRead(1L);

		assertTrue(r.isReadStatus());
	}

	@Test
	@DisplayName("markAsRead: not found → throws RuntimeException")
	void testMarkAsRead_notFound_throws() {
		when(notificationRepository.findById(99L)).thenReturn(Optional.empty());
		assertThrows(RuntimeException.class, () -> notificationService.markAsRead(99L));
	}

	@Test
	@DisplayName("getUnreadByUser: returns unread notifications")
	void testGetUnreadByUser() {
		when(notificationRepository.findByUserIdAndReadStatusFalseOrderBySentAtDesc(1L))
				.thenReturn(List.of(smsNotif, emailNotif));

		List<NotificationDtos.NotificationResponse> r = notificationService.getUnreadByUser(1L);

		assertEquals(2, r.size());
		assertFalse(r.get(0).isReadStatus());
	}

	@Test
	@DisplayName("getUnreadCount: returns count of unread notifications")
	void testGetUnreadCount() {
		when(notificationRepository.countByUserIdAndReadStatusFalse(1L)).thenReturn(5L);
		assertEquals(5, notificationService.getUnreadCount(1L));
	}

	// ═══════════════════════════════════════════════════════════════════
	// DELETE / CLEAR / UTILITY TESTS (5 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("deleteNotification: existing → deleted successfully")
	void testDeleteNotification() {
		when(notificationRepository.findById(1L)).thenReturn(Optional.of(smsNotif));

		String result = notificationService.deleteNotification(1L);

		assertEquals("Notification deleted successfully", result);
		verify(notificationRepository).delete(smsNotif);
	}

	@Test
	@DisplayName("deleteNotification: not found → throws RuntimeException")
	void testDeleteNotification_notFound_throws() {
		when(notificationRepository.findById(99L)).thenReturn(Optional.empty());
		assertThrows(RuntimeException.class, () -> notificationService.deleteNotification(99L));
	}

	@Test
	@DisplayName("clearUserNotifications: deletes all for user")
	void testClearUserNotifications() {
		String result = notificationService.clearUserNotifications(1L);

		assertEquals("All notifications cleared for user 1", result);
		verify(notificationRepository).deleteAllByUserId(1L);
	}

	@Test
	@DisplayName("getAll: returns all notifications ordered by date")
	void testGetAll() {
		when(notificationRepository.findAllByOrderBySentAtDesc())
				.thenReturn(List.of(smsNotif, emailNotif, pushNotif));

		List<NotificationDtos.NotificationResponse> r = notificationService.getAll();

		assertEquals(3, r.size());
	}

	@Test
	@DisplayName("getCount: returns total notification count")
	void testGetCount() {
		when(notificationRepository.count()).thenReturn(100L);
		assertEquals(100L, notificationService.getCount());
	}
}
