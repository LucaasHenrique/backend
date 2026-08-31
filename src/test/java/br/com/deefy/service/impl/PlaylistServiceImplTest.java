package br.com.deefy.service.impl;

import br.com.deefy.dto.request.PlaylistRequestDTO;
import br.com.deefy.exception.MusicNotFoundException;
import br.com.deefy.exception.PlaylistException;
import br.com.deefy.exception.UsuarioNaoEncontradoException;
import br.com.deefy.model.Music;
import br.com.deefy.model.Playlist;
import br.com.deefy.model.User;
import br.com.deefy.repository.MusicRepository;
import br.com.deefy.repository.PlaylistRepository;
import br.com.deefy.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlaylistServiceImplTest {

    @Mock
    private PlaylistRepository playlistRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MusicRepository musicRepository;

    @InjectMocks
    private PlaylistServiceImpl playlistService;

    private User user;
    private Playlist playlist;
    private Music music;
    private PlaylistRequestDTO playlistRequest;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);

        music = new Music();
        music.setId(1L);
        music.setTitle("Test Music");

        playlist = new Playlist(1L, user, "Test Playlist", false, null, List.of(music));

        playlistRequest = new PlaylistRequestDTO();
        playlistRequest.setName("Nova Playlist");
        playlistRequest.setPublica(false);
        playlistRequest.setDescription("Description");
        playlistRequest.setCoverUrl("http://cover.url");
    }

    @Test
    void createPlaylist_Success() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        Playlist result = playlistService.createPlaylist(playlist, 1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals(user, result.getOwner());
        verify(userRepository).findById(1L);
        verify(playlistRepository).save(playlist);
    }

    @Test
    void createPlaylist_UserNotFound_ThrowsException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> playlistService.createPlaylist(playlist, 99L));
        verify(playlistRepository, never()).save(any());
    }

    @Test
    void findAllByOwner_Success() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        playlistService.findAllByOwner(1L);
        verify(playlistRepository).findPersonalByOwnerIdExcludingGlobalOwner(1L, "deefy.admin@deefy.com");
    }

    @Test
    void findById_Success_WhenOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        Playlist result = playlistService.findById(1L, 1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        verify(playlistRepository).findById(1L);
    }

    @Test
    void findById_ThrowsException_WhenNotFound() {
        when(playlistRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(PlaylistException.class,
                () -> playlistService.findById(99L, 1L));
    }

    @Test
    void findById_ThrowsException_WhenNotOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.findById(1L, 99L));
    }

    @Test
    void findAccessibleById_Success_WhenOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        Playlist result = playlistService.findAccessibleById(1L, 1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
    }

    @Test
    void findAccessibleById_Success_WhenPublic() {
        playlist.setPublica(true);

        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        Playlist result = playlistService.findAccessibleById(1L, 99L);

        assertNotNull(result);
    }

    @Test
    void findAccessibleById_ThrowsException_WhenNoAccess() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.findAccessibleById(1L, 99L));
    }

    @Test
    void updateName_Success_WhenOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        Playlist result = playlistService.updateName(1L, playlistRequest, 1L);

        assertNotNull(result);
        assertEquals("Nova Playlist", result.getName());
        verify(playlistRepository).save(playlist);
    }

    @Test
    void updateName_ThrowsException_WhenNotOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.updateName(1L, playlistRequest, 99L));
    }

    @Test
    void updateName_ThrowsException_WhenPlaylistNotFound() {
        when(playlistRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(PlaylistException.class,
                () -> playlistService.updateName(99L, playlistRequest, 1L));
    }

    @Test
    void deletePlaylist_Success_WhenOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertDoesNotThrow(() -> playlistService.deletePlaylist(1L, 1L));
        verify(playlistRepository).delete(playlist);
    }

    @Test
    void deletePlaylist_ThrowsException_WhenNotOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.deletePlaylist(1L, 99L));
    }

    @Test
    void addMusicToPlaylist_Success() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));
        when(musicRepository.findById(1L)).thenReturn(Optional.of(music));

        Playlist result = playlistService.addMusicToPlaylist(1L, 1L, 1L);

        assertNotNull(result);
        assertTrue(result.getTracks().contains(music));
        verify(playlistRepository).save(playlist);
    }

    @Test
    void addMusicToPlaylist_ThrowsException_WhenNotOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.addMusicToPlaylist(1L, 1L, 99L));
    }

    @Test
    void addMusicToPlaylist_ThrowsException_WhenMusicNotFound() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));
        when(musicRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(MusicNotFoundException.class,
                () -> playlistService.addMusicToPlaylist(1L, 99L, 1L));
    }

    @Test
    void addMusicToPlaylist_ThrowsException_WhenMusicAlreadyInPlaylist() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.addMusicToPlaylist(1L, 1L, 1L));
    }

    @Test
    void removeMusicFromPlaylist_Success() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        Playlist result = playlistService.removeMusicFromPlaylist(1L, 1L, 1L);

        assertNotNull(result);
        verify(playlistRepository).save(playlist);
    }

    @Test
    void removeMusicFromPlaylist_ThrowsException_WhenNotOwner() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.removeMusicFromPlaylist(1L, 1L, 99L));
    }

    @Test
    void removeMusicFromPlaylist_ThrowsException_WhenMusicNotInPlaylist() {
        when(playlistRepository.findById(1L)).thenReturn(Optional.of(playlist));

        assertThrows(PlaylistException.class,
                () -> playlistService.removeMusicFromPlaylist(1L, 99L, 1L));
    }
}