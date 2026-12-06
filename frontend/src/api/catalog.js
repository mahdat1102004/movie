import api from './client';

const get = (url, params) => api.get(url, { params }).then((r) => r.data);

export const catalogApi = {
  movies: (params) => get('/catalog/movies', params),
  movie: (id) => get(`/catalog/movies/${id}`),
  cinemas: (city) => get('/catalog/cinemas', city ? { city } : undefined),
  showtimeDates: (movieId) => get(`/catalog/showtimes/movie/${movieId}/dates`),
  showtimesByMovie: (movieId, date, city) =>
    get(`/catalog/showtimes/movie/${movieId}`, { date, ...(city ? { city } : {}) }),
  showtime: (id) => get(`/catalog/showtimes/${id}`),
  cinema: (id) => get(`/catalog/cinemas/${id}`),
  roomsByCinema: (cinemaId) => get(`/catalog/rooms/cinema/${cinemaId}`),
  showtimesByCinema: (cinemaId, date) => get(`/catalog/showtimes/cinema/${cinemaId}`, { date }),
  seatMap: (roomId) => get(`/catalog/rooms/${roomId}/seats`),
};
