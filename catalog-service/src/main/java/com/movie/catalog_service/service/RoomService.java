package com.movie.catalog_service.service;

import com.movie.catalog_service.dto.request.RoomRequest;
import com.movie.catalog_service.dto.response.RoomResponse;
import com.movie.catalog_service.dto.response.SeatMapResponse;
import com.movie.catalog_service.dto.response.SeatResponse;
import com.movie.catalog_service.entity.Cinema;
import com.movie.catalog_service.entity.Room;
import com.movie.catalog_service.entity.Seat;
import com.movie.catalog_service.entity.SeatType;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.exception.ResourceNotFoundException;
import com.movie.catalog_service.repository.CinemaRepository;
import com.movie.catalog_service.repository.RoomRepository;
import com.movie.catalog_service.repository.SeatRepository;
import com.movie.catalog_service.repository.ShowtimeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RoomService {

    private final RoomRepository roomRepository;
    private final CinemaRepository cinemaRepository;
    private final SeatRepository seatRepository;
    private final ShowtimeRepository showtimeRepository;

    @Transactional(readOnly = true)
    public List<RoomResponse> listByCinema(String cinemaId) {
        return roomRepository.findByCinemaIdOrderByNameAsc(cinemaId).stream().map(RoomResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RoomResponse getById(String id) {
        return RoomResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public SeatMapResponse getSeatMap(String roomId) {
        Room room = find(roomId);
        List<SeatResponse> seats = seatRepository.findByRoomIdOrderByGridRowAscGridColumnAsc(roomId)
                .stream().map(SeatResponse::from).toList();
        return new SeatMapResponse(room.getId(), room.getName(), room.getRowCount(), room.getColumnCount(), seats);
    }

    /** Tạo phòng và tự sinh ghế: hàng A, B, C...; mỗi hàng đánh số 1..columnCount */
    @Transactional
    public RoomResponse create(RoomRequest req) {
        Cinema cinema = cinemaRepository.findById(req.cinemaId())
                .orElseThrow(() -> new ResourceNotFoundException("rạp", req.cinemaId()));
        if (!cinema.getActive()) {
            throw new BadRequestException("Rạp đã ngừng hoạt động");
        }
        if (roomRepository.existsByCinemaIdAndNameIgnoreCase(cinema.getId(), req.name().trim())) {
            throw new BadRequestException("Rạp đã có phòng tên '" + req.name().trim() + "'");
        }
        int vipRows = req.vipRows() == null ? 0 : req.vipRows();
        if (vipRows >= req.rowCount()) {
            throw new BadRequestException("Số hàng VIP phải nhỏ hơn tổng số hàng");
        }

        Room room = Room.builder()
                .cinema(cinema).name(req.name().trim())
                .rowCount(req.rowCount()).columnCount(req.columnCount())
                .build();
        room.getSeats().addAll(generateSeats(room, vipRows));
        return RoomResponse.from(roomRepository.save(room));
    }

    /** Chỉ cho đổi tên; đổi kích thước sẽ làm lệch ghế của vé đã bán nên không hỗ trợ */
    @Transactional
    public RoomResponse rename(String id, String name) {
        Room room = find(id);
        room.setName(name.trim());
        return RoomResponse.from(room);
    }

    @Transactional
    public void delete(String id) {
        Room room = find(id);
        if (showtimeRepository.existsByRoomId(id)) {
            room.setActive(false);   // đã có suất chiếu: chỉ ngừng hoạt động
        } else {
            roomRepository.delete(room);
        }
    }

    Room find(String id) {
        return roomRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("phòng", id));
    }

    /** VIP là vipRows hàng cuối (xa màn hình nhất) */
    public static List<Seat> generateSeats(Room room, int vipRows) {
        List<Seat> seats = new ArrayList<>(room.getRowCount() * room.getColumnCount());
        for (int r = 1; r <= room.getRowCount(); r++) {
            String rowName = String.valueOf((char) ('A' + r - 1));
            SeatType type = r > room.getRowCount() - vipRows ? SeatType.VIP : SeatType.NORMAL;
            for (int c = 1; c <= room.getColumnCount(); c++) {
                seats.add(Seat.builder()
                        .room(room).rowName(rowName).seatLabel(rowName + c)
                        .seatType(type).gridRow(r).gridColumn(c)
                        .build());
            }
        }
        return seats;
    }
}
