package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/**
 * L'identité d'une personne telle qu'un index patient l'envoie (critère 19.9, ADR-0065) : ses identifiants (PID-3,
 * avec leur autorité), son NAM — l'identifiant dont le type est JHN ou l'autorité RAMQ —, son nom et son prénom
 * (PID-5), sa date de naissance (PID-7) et son téléphone (PID-13).
 */
public record IdentiteRecue(List<ReglesDesSituations.IdentifiantDuPatient> identifiants,
                            Optional<NumeroAssuranceMaladie> nam, String nom, String prenom,
                            Optional<LocalDate> naissance, Optional<String> telephone) {

    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;

    public IdentiteRecue {
        identifiants = List.copyOf(identifiants);
    }

    /** L'identité lue d'un segment PID; un NAM ou une date de naissance illisibles sont une erreur de contenu (AE). */
    public static IdentiteRecue lire(SegmentHl7 pid) {
        List<ReglesDesSituations.IdentifiantDuPatient> identifiants = identifiants(pid, 3);
        Optional<NumeroAssuranceMaladie> nam = pid.repetitions(3).stream()
                .filter(cx -> "JHN".equals(pid.composantDe(cx, 5)) || "RAMQ".equals(pid.composantDe(cx, 4)))
                .map(cx -> pid.composantDe(cx, 1).strip()).filter(valeur -> !valeur.isEmpty()).findFirst()
                .map(IdentiteRecue::nam);
        return new IdentiteRecue(identifiants, nam, pid.composant(5, 1).strip(), pid.composant(5, 2).strip(),
                naissance(pid.champ(7)), Optional.of(pid.champ(13).strip()).filter(tel -> !tel.isEmpty()));
    }

    /** Les identifiants d'un champ de type CX (PID-3, MRG-1) qui nomment leur autorité. */
    static List<ReglesDesSituations.IdentifiantDuPatient> identifiants(SegmentHl7 segment, int champ) {
        return segment.repetitions(champ).stream()
                .map(cx -> new ReglesDesSituations.IdentifiantDuPatient(segment.composantDe(cx, 1).strip(),
                        segment.composantDe(cx, 4).strip()))
                .filter(identifiant -> !identifiant.valeur().isEmpty() && !identifiant.autorite().isEmpty()).toList();
    }

    private static NumeroAssuranceMaladie nam(String valeur) {
        try {
            return new NumeroAssuranceMaladie(valeur);
        } catch (RegleMetierViolee invalide) {
            throw RefusHl7.erreur(CodeDErreurHl7.TYPE_DE_DONNEE, "PID", "Le NAM reçu en PID-3 est invalide.");
        }
    }

    private static Optional<LocalDate> naissance(String valeur) {
        if (valeur.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(valeur.strip().substring(0, Math.min(8, valeur.strip().length())),
                    DATE));
        } catch (DateTimeParseException illisible) {
            throw RefusHl7.erreur(CodeDErreurHl7.TYPE_DE_DONNEE, "PID", "PID-7 (date de naissance) est illisible.");
        }
    }

    /** L'identifiant de l'autorité donnée, s'il est reçu. */
    public Optional<String> identifiantDe(String autorite) {
        return identifiants.stream().filter(identifiant -> identifiant.autorite().equals(autorite))
                .map(ReglesDesSituations.IdentifiantDuPatient::valeur).findFirst();
    }

    /** L'identité complète au sens du registre : NAM, nom, prénom et date de naissance; sinon rien. */
    public Optional<Usager.Identite> enIdentite() {
        if (nam.isEmpty() || nom.isEmpty() || prenom.isEmpty() || naissance.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Usager.Identite(nam.get(), nom, prenom, naissance.get(), telephone.orElse(null), null));
    }
}
