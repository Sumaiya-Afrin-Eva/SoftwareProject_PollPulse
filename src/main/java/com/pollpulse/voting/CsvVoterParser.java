package com.pollpulse.voting;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.pollpulse.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Reads the single-column {@code email} CSV used to import voters.
 *
 * <p>Deliberately strict: the upload has to be small, clearly a CSV, and carry the
 * {@code email} header, so a wrong file is rejected before any voter is touched.
 */
@Component
public class CsvVoterParser {

    private static final long MAX_BYTES = 1024L * 1024L;
    private static final int MAX_ROWS = 5000;
    private static final String HEADER = "email";
    private static final String BOM = "\uFEFF";

    /** Returns the normalised emails in file order. */
    public List<String> parse(MultipartFile file) {
        validateFile(file);

        List<String> emails = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null || !HEADER.equals(normalise(header))) {
                throw new BadRequestException("CSV header must be a single 'email' column");
            }

            String line;
            while ((line = reader.readLine()) != null) {
                String email = normalise(line);
                if (email.isEmpty()) {
                    continue;
                }
                emails.add(email);
                if (emails.size() > MAX_ROWS) {
                    throw new BadRequestException("CSV must contain at most " + MAX_ROWS + " email rows");
                }
            }
        } catch (IOException exception) {
            throw new BadRequestException("Could not read the CSV file");
        }

        if (emails.isEmpty()) {
            throw new BadRequestException("CSV file contains no voter rows");
        }
        return emails;
    }

    private static void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("CSV file is empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("CSV file must be 1 MB or smaller");
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new BadRequestException("File must be a .csv file");
        }
        String contentType = file.getContentType();
        if (contentType == null
                || !(contentType.equalsIgnoreCase("text/csv")
                        || contentType.equalsIgnoreCase("text/plain"))) {
            throw new BadRequestException("File must have content type text/csv or text/plain");
        }
    }

    private static String normalise(String value) {
        String trimmed = value.trim();
        if (trimmed.startsWith(BOM)) {
            trimmed = trimmed.substring(BOM.length()).trim();
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
