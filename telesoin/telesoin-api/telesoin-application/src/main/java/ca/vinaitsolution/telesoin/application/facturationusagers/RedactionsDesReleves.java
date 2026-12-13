package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Les rédactions offertes, par format : un format nouveau s'ajoute par un adaptateur, sans toucher à ce registre. */
public class RedactionsDesReleves {

    private final Map<FormatDExport, RedactionDuReleve> parFormat;

    public RedactionsDesReleves(List<RedactionDuReleve> redactions) {
        this.parFormat = redactions.stream()
                .collect(Collectors.toUnmodifiableMap(RedactionDuReleve::format, Function.identity()));
    }

    public DocumentExporte rediger(FormatDExport format, ReleveARediger releve) {
        RedactionDuReleve redaction = parFormat.get(format);
        if (redaction == null) {
            throw new RegleMetierViolee("refus.application.facturationusagers.format-non-offert",
                    "Le format {{format}} n'est pas offert pour un relevé.",
                    ParametreDeRefus.texte("format", String.valueOf(format)));
        }
        return redaction.rediger(releve);
    }
}
