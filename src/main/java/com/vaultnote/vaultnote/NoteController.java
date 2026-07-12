package com.vaultnote.vaultnote;

import com.vaultnote.cache.LRUCache;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

@RestController
@RequestMapping("/notes")
public class NoteController {

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private LRUCache<Long, Note> noteCache;

    @Autowired
    private NoteProcessor noteProcessor;

    @Autowired
    private ExecutorService noteProcessingExecutor;

    @PostMapping
    public Note createNote(@RequestBody Note note) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        note.setOwner(username);
        note.setProcessing(true);
        Note saved = noteRepository.save(note);

        CompletableFuture.runAsync(() -> {
            int wordCount = noteProcessor.countWords(saved.getContent());
            String tags = noteProcessor.detectTags(saved.getContent());

            saved.setWordCount(wordCount);
            saved.setTags(tags);
            saved.setProcessing(false);
            noteRepository.save(saved);
            noteCache.invalidate(saved.getId());
        }, noteProcessingExecutor);

        return saved;
    }

    @GetMapping
    public List<Note> getMyNotes() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return noteRepository.findByOwner(username);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Note> getNote(@PathVariable Long id) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        Note cached = noteCache.get(id);
        if (cached != null) {
            if (!cached.getOwner().equals(username)) {
                return ResponseEntity.status(403).build();
            }
            return ResponseEntity.ok(cached);
        }

        Optional<Note> note = noteRepository.findById(id);
        if (note.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        if (!note.get().getOwner().equals(username)) {
            return ResponseEntity.status(403).build();
        }

        noteCache.put(id, note.get());
        return ResponseEntity.ok(note.get());
    }

    @PutMapping("/{id}")
    public ResponseEntity<Note> updateNote(@PathVariable Long id, @RequestBody Note updatedNote) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        Optional<Note> existingNote = noteRepository.findById(id);

        if (existingNote.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Note note = existingNote.get();

        if (!note.getOwner().equals(username)) {
            return ResponseEntity.status(403).build();
        }

        note.setTitle(updatedNote.getTitle());
        note.setContent(updatedNote.getContent());
        noteRepository.save(note);
        noteCache.invalidate(id);

        return ResponseEntity.ok(note);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteNote(@PathVariable Long id) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        Optional<Note> existingNote = noteRepository.findById(id);

        if (existingNote.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        if (!existingNote.get().getOwner().equals(username)) {
            return ResponseEntity.status(403).build();
        }

        noteRepository.deleteById(id);
        noteCache.invalidate(id);
        return ResponseEntity.noContent().build();
    }
}