package com.askmycodebase.service;

import com.askmycodebase.dto.IngestResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class IngestionService{

    private static final Set<String> SUPPORTED_EXT = Set.of(
            ".java", ".kt",".py",".js",".ts",".tsx",
            ".md",".yml",".yaml",".xml",".json",
            ".sql",".go",".rs",".rb",".cs"
    );

    private static final long MAX_FILE_BYTES = 256 * 1024L;
    private static final int CHUNK_CHARS = 2000;
    private static final int CHUNK_OVERLAP = 200;

    private final VectorStore vectorStore;

    public IngestResponse ingestPath(String pathStr) {
        Path root = Path.of(pathStr).toAbsolutePath().normalize();
        if(!Files.exists(root)){
            throw new IllegalArgumentException("Path doesnot exist:" + root);
        }
        long start = System.currentTimeMillis();
        List<Document> docs = new ArrayList<>();

        try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(Files:: isRegularFile)
                    .filter(this::isSupported)
                    .filter(this::isSmallEnough)
                    .forEach(p -> readDocument(root,p).ifPresent(docs::add));
        } catch (IOException e){
            throw new RuntimeException("failed to walk path" + root, e);
        }

        log.info("Read {} files from {}", docs.size(), root);

        if(docs.isEmpty()){
            return new IngestResponse(0,0,System.currentTimeMillis()-start);
        }

        List<Document> chunks = chunkAll(docs);
        log.info("Split into {} chunks; embedding and storing in pgvector...", chunks.size());

        vectorStore.add(chunks);
        long elapsed = System.currentTimeMillis() - start;
        log.info("Ingestion complete: {} files, {} chunks in {} ms", docs.size(), chunks.size(), elapsed);

        return new IngestResponse(docs.size(), chunks.size(), elapsed);
    }

    private List<Document> chunkAll(List<Document> docs){
        List<Document> chunks = new ArrayList<>();
        for(Document doc : docs){
            String text = doc.getText();
            if(text == null || text.isBlank()){
                continue;
            }
            int start =0;
            int chunkIdx = 0;
            while(start < text.length()){
                int end = Math.min(start+ CHUNK_CHARS, text.length());
                String piece = text.substring(start,end);
                Map<String, Object> meta = new HashMap<>(doc.getMetadata());
                meta.put("chunk_index", chunkIdx++);
                chunks.add(new Document(piece, meta));
                if(end == text.length()) break;
                start = end - CHUNK_OVERLAP;
            }
        }
        return chunks;
    }

    private boolean isSupported(Path p){
        String n = p.getFileName().toString().toLowerCase();
        return SUPPORTED_EXT.stream().anyMatch(n::endsWith);
    }

    private boolean isSmallEnough(Path p){
        try{
            return Files.size(p) <= MAX_FILE_BYTES;
        }catch (IOException e){
            return false;
        }
    }

    private Optional<Document> readDocument(Path root, Path file){
        try{
            String content = Files.readString(file);
            if(content.isBlank()){
                return Optional.empty();
            }
            Map<String,Object> metadata = new HashMap<>();
            metadata.put("source", root.relativize(file).toString().replace('\\', '/'));
            return Optional.of(new Document(content, metadata));
        } catch (IOException e) {
            log.warn("Skipping unreadable file{}:{}", file, e.getMessage());
            return Optional.empty();
        }
    }
}