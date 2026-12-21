package com.example.vivuviet.service.dashboard;

import com.example.vivuviet.dto.response.dashboard.RevenueOverviewResponse;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.util.Enums.TicketStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RevenueServiceImpl implements RevenueService {

    private final BusCompanyRepository busCompanyRepository;
    private final TripRepository tripRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;

    @Override
    @Transactional(readOnly = true)
    public RevenueOverviewResponse getRevenueOverview(
            UUID companyId, LocalDate from, LocalDate to, TicketStatus status, UUID routeId) {
        BusCompany company = busCompanyRepository.findById(companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy nhà xe"));

        ZoneId zoneId = ZoneId.of(company.getTimezone());
        LocalDate today = LocalDate.now(zoneId);
        LocalDate effectiveTo = to != null ? to : today;
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(29);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw ApplicationException.badRequest("Ngày bắt đầu không được lớn hơn ngày kết thúc");
        }
        TicketStatus targetStatus = status != null ? status : TicketStatus.CONFIRMED;

        long daysSpan = ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1;
        LocalDate prevFrom = effectiveFrom.minusDays(daysSpan);
        LocalDate prevTo = effectiveFrom.minusDays(1);

        OffsetDateTime fromAt = effectiveFrom.atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime toAt = effectiveTo.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime prevFromAt = prevFrom.atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime prevToAt = prevTo.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime();

        List<Trip> trips = tripRepository.findCompanyTrips(companyId, null, routeId, fromAt, toAt);
        List<Ticket> allTickets = ticketRepository.findAllForCompanyTripsInRange(companyId, fromAt, toAt, routeId);
        List<Ticket> prevAllTickets = ticketRepository.findAllForCompanyTripsInRange(companyId, prevFromAt, prevToAt, routeId);

        List<Ticket> matchingTickets = allTickets.stream().filter(t -> t.getStatus() == targetStatus).toList();
        List<Ticket> prevMatchingTickets = prevAllTickets.stream().filter(t -> t.getStatus() == targetStatus).toList();
        List<Ticket> confirmedTickets = allTickets.stream().filter(t -> t.getStatus() == TicketStatus.CONFIRMED).toList();
        List<Ticket> prevConfirmedTickets = prevAllTickets.stream().filter(t -> t.getStatus() == TicketStatus.CONFIRMED).toList();
        long cancelledTickets = allTickets.stream().filter(t -> t.getStatus() == TicketStatus.CANCELLED).count();

        // Actual cash collected must include all ticket_collections regardless of later ticket/trip cancellation (BR-26)
        Map<UUID, TicketCollection> collections = loadCollections(allTickets);
        Map<UUID, TicketCollection> prevCollections = loadCollections(prevAllTickets);

        long totalRevenue = matchingTickets.stream().mapToLong(Ticket::getFareAmount).sum();
        long prevRevenue = prevMatchingTickets.stream().mapToLong(Ticket::getFareAmount).sum();
        long collectedRevenue = collections.values().stream().mapToLong(TicketCollection::getCollectedAmount).sum();
        long prevCollectedRevenue = prevCollections.values().stream().mapToLong(TicketCollection::getCollectedAmount).sum();
        // Money collected for tickets later cancelled (trip/booking cancellation) is kept in collectedRevenue and broken out here for refund reconciliation (BR-26)
        long cancelledCollectedRevenue = allTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.CANCELLED)
                .map(t -> collections.get(t.getId()))
                .filter(Objects::nonNull)
                .mapToLong(TicketCollection::getCollectedAmount)
                .sum();
        long cancelledCollectedTickets = allTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.CANCELLED && collections.containsKey(t.getId()))
                .count();

        // Daily periods & daily collections
        Map<LocalDate, List<Ticket>> matchingByDate = matchingTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getDepartureAt().atZoneSameInstant(zoneId).toLocalDate()));
        Map<LocalDate, List<Ticket>> confirmedByDate = confirmedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getDepartureAt().atZoneSameInstant(zoneId).toLocalDate()));
        Map<LocalDate, List<Ticket>> allByDate = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getDepartureAt().atZoneSameInstant(zoneId).toLocalDate()));

        List<RevenueOverviewResponse.PeriodItem> periods = new ArrayList<>();
        List<RevenueOverviewResponse.DailyCollectionItem> daily = new ArrayList<>();
        for (LocalDate d = effectiveFrom; !d.isAfter(effectiveTo); d = d.plusDays(1)) {
            List<Ticket> mDay = matchingByDate.getOrDefault(d, List.of());
            periods.add(RevenueOverviewResponse.PeriodItem.builder()
                    .date(d)
                    .revenue(mDay.stream().mapToLong(Ticket::getFareAmount).sum())
                    .tickets(mDay.size())
                    .build());

            List<Ticket> cDay = confirmedByDate.getOrDefault(d, List.of());
            List<Ticket> aDay = allByDate.getOrDefault(d, List.of());
            long dayExpected = cDay.stream().mapToLong(Ticket::getFareAmount).sum();
            long dayCollected = aDay.stream()
                    .map(t -> collections.get(t.getId()))
                    .filter(c -> c != null)
                    .mapToLong(TicketCollection::getCollectedAmount)
                    .sum();
            long dayCollectedCount = aDay.stream().filter(t -> collections.containsKey(t.getId())).count();
            daily.add(RevenueOverviewResponse.DailyCollectionItem.builder()
                    .date(d)
                    .expectedRevenue(dayExpected)
                    .collectedRevenue(dayCollected)
                    .bookedTickets(cDay.size())
                    .collectedTickets(dayCollectedCount)
                    .build());
        }

        long confirmedCollectedCount = confirmedTickets.stream().filter(t -> collections.containsKey(t.getId())).count();
        Double collectionRate = confirmedTickets.isEmpty()
                ? null
                : Math.round((confirmedCollectedCount * 1000.0) / confirmedTickets.size()) / 10.0;

        RevenueOverviewResponse.ReportBlock reportBlock = RevenueOverviewResponse.ReportBlock.builder()
                .from(effectiveFrom)
                .to(effectiveTo)
                .currency("VND")
                .totalRevenue(totalRevenue)
                .totalTickets(matchingTickets.size())
                .previousRevenue(prevRevenue)
                .previousTickets(prevMatchingTickets.size())
                .revenueChangePct(changePct(totalRevenue, prevRevenue))
                .ticketsChangePct(changePct(matchingTickets.size(), prevMatchingTickets.size()))
                .periods(periods)
                .analytics(RevenueOverviewResponse.AnalyticsBlock.builder()
                        .collectedRevenue(collectedRevenue)
                        .previousCollectedRevenue(prevCollectedRevenue)
                        .collectedRevenueChangePct(changePct(collectedRevenue, prevCollectedRevenue))
                        .bookedTickets(confirmedTickets.size())
                        .collectedTickets(collections.size())
                        .cancelledCollectedRevenue(cancelledCollectedRevenue)
                        .cancelledCollectedTickets(cancelledCollectedTickets)
                        .collectionRate(collectionRate)
                        .cancelledTickets(cancelledTickets)
                        .daily(daily)
                        .build())
                .build();

        // 2. By Route
        Map<UUID, List<Ticket>> allByRoute = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getRoute().getId()));
        List<RevenueOverviewResponse.RouteRevenueItem> byRoute = allByRoute.entrySet().stream()
                .filter(e -> e.getValue().stream().anyMatch(
                        t -> t.getStatus() == TicketStatus.CONFIRMED || collections.containsKey(t.getId())))
                .map(e -> {
                    List<Ticket> rTickets = e.getValue();
                    Route r = rTickets.get(0).getBooking().getTrip().getRoute();
                    long expected = rTickets.stream()
                            .filter(t -> t.getStatus() == TicketStatus.CONFIRMED)
                            .mapToLong(Ticket::getFareAmount)
                            .sum();
                    long collected = rTickets.stream()
                            .map(t -> collections.get(t.getId()))
                            .filter(c -> c != null)
                            .mapToLong(TicketCollection::getCollectedAmount)
                            .sum();
                    long colCount = rTickets.stream().filter(t -> collections.containsKey(t.getId())).count();
                    return RevenueOverviewResponse.RouteRevenueItem.builder()
                            .routeId(r.getId())
                            .routeCode(r.getCode())
                            .routeName(r.getName())
                            .expectedRevenue(expected)
                            .collectedRevenue(collected)
                            .collectedTickets(colCount)
                            .build();
                })
                .sorted(Comparator.comparingLong(RevenueOverviewResponse.RouteRevenueItem::getCollectedRevenue).reversed())
                .toList();

        // 3. Reconciliation per Trip
        Map<UUID, List<Ticket>> confirmedByTrip = confirmedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getId()));
        Map<UUID, List<Ticket>> allByTrip = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getId()));

        List<RevenueOverviewResponse.ReconciliationBlock.TripReconciliationItem> recTrips = new ArrayList<>();
        long mismatched = 0;
        long totalBooked = 0;
        long totalCollectedTickets = 0;
        long totalExpected = 0;
        long totalCollected = 0;
        long totalWages = 0;

        for (Trip trip : trips) {
            List<Ticket> tConfirmed = confirmedByTrip.getOrDefault(trip.getId(), List.of());
            List<Ticket> tAll = allByTrip.getOrDefault(trip.getId(), List.of());
            long expected = tConfirmed.stream().mapToLong(Ticket::getFareAmount).sum();
            long collected = tAll.stream()
                    .map(t -> collections.get(t.getId()))
                    .filter(c -> c != null)
                    .mapToLong(TicketCollection::getCollectedAmount)
                    .sum();
            long colCount = tAll.stream().filter(t -> collections.containsKey(t.getId())).count();
            long diff = collected - expected;
            if (diff != 0) {
                mismatched++;
            }
            long wage = trip.getDriverWage() != null ? trip.getDriverWage() : 0L;

            totalBooked += tConfirmed.size();
            totalCollectedTickets += colCount;
            totalExpected += expected;
            totalCollected += collected;
            totalWages += wage;

            recTrips.add(RevenueOverviewResponse.ReconciliationBlock.TripReconciliationItem.builder()
                    .tripId(trip.getId())
                    .tripCode(trip.getTripCode())
                    .routeId(trip.getRoute().getId())
                    .routeName(trip.getRoute().getName())
                    .departureAt(trip.getDepartureAt())
                    .bookedTickets(tConfirmed.size())
                    .collectedTickets(colCount)
                    .expectedRevenue(expected)
                    .collectedRevenue(collected)
                    .driverWage(wage)
                    .difference(diff)
                    .build());
        }

        RevenueOverviewResponse.ReconciliationBlock reconciliation = RevenueOverviewResponse.ReconciliationBlock.builder()
                .mismatchedTrips(mismatched)
                .totals(RevenueOverviewResponse.ReconciliationBlock.Totals.builder()
                        .bookedTickets(totalBooked)
                        .collectedTickets(totalCollectedTickets)
                        .expectedRevenue(totalExpected)
                        .collectedRevenue(totalCollected)
                        .driverWages(totalWages)
                        .difference(totalCollected - totalExpected)
                        .build())
                .trips(recTrips)
                .build();

        return RevenueOverviewResponse.builder()
                .report(reportBlock)
                .byRoute(byRoute)
                .reconciliation(reconciliation)
                .build();
    }

    private Map<UUID, TicketCollection> loadCollections(List<Ticket> tickets) {
        if (tickets.isEmpty()) return Map.of();
        Map<UUID, TicketCollection> map = new HashMap<>();
        for (TicketCollection tc : ticketCollectionRepository.findAllByTicketIdInWithCollector(
                tickets.stream().map(Ticket::getId).toList())) {
            map.put(tc.getTicketId(), tc);
        }
        return map;
    }

    private Double changePct(long current, long previous) {
        if (previous == 0) return null;
        return Math.round(((current - previous) * 1000.0) / previous) / 10.0;
    }
}
