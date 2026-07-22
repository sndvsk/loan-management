package loan.web;

import java.util.Locale;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Case-insensitive binding for the {@code ?format=} query param, so {@code json}, {@code CSV} and
 * {@code Pdf} all resolve. Spring Boot auto-registers {@link Converter} beans into the MVC
 * conversion service. An unknown value throws, which Spring turns into a 400.
 */
@Component
class ExportFormatConverter implements Converter<String, ExportFormat> {

    @Override
    public ExportFormat convert(String source) {
        return ExportFormat.valueOf(source.trim().toUpperCase(Locale.ROOT));
    }
}
