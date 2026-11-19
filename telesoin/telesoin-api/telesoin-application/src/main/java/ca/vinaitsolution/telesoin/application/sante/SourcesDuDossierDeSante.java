package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.sante.LectureDuDossierDeSante;
import ca.vinaitsolution.telesoin.domain.sante.ResumeSante;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Sources tirées du dossier de santé — allergies, problèmes actifs, médication active, statut
 * allergique —, lues par sa seule porte, {@link LectureDuDossierDeSante} (AD-36) : aucun agrégat du
 * dossier de santé ne franchit la frontière du contexte.
 *
 * <p>Le résumé ne date pas ses lignes : la date affichée est celle de la lecture, ce que le libellé
 * de la provenance rend explicite.
 */
public class SourcesDuDossierDeSante implements SourcesDuDossier {

    public static final String ALLERGIES = "SANTE.ALLERGIES";
    public static final String PROBLEMES = "SANTE.PROBLEMES_ACTIFS";
    public static final String MEDICATION = "SANTE.MEDICATION_ACTIVE";
    public static final String STATUT_ALLERGIQUE = "SANTE.STATUT_ALLERGIQUE";

    private static final String SEPARATEUR = "; ";

    private static final Map<String, Function<ResumeSante, String>> LECTURES = Map.of(
            ALLERGIES, resume -> String.join(SEPARATEUR, resume.allergies()),
            PROBLEMES, resume -> String.join(SEPARATEUR, resume.problemesActifs()),
            MEDICATION, resume -> String.join(SEPARATEUR, resume.medicationActive()),
            STATUT_ALLERGIQUE, ResumeSante::statutAllergique);

    private final LectureDuDossierDeSante dossierDeSante;

    public SourcesDuDossierDeSante(LectureDuDossierDeSante dossierDeSante) {
        this.dossierDeSante = dossierDeSante;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(ALLERGIES, "Allergies et intolérances (dossier de santé, lu à l'ouverture)",
                        TypeQuestion.TEXTE),
                new SourceDeclaree(PROBLEMES, "Problèmes de santé actifs (dossier de santé, lu à l'ouverture)",
                        TypeQuestion.TEXTE),
                new SourceDeclaree(MEDICATION, "Médication active (dossier de santé, lue à l'ouverture)",
                        TypeQuestion.TEXTE),
                new SourceDeclaree(STATUT_ALLERGIQUE, "Statut allergique (dossier de santé, lu à l'ouverture)",
                        TypeQuestion.TEXTE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        if (codes.stream().noneMatch(LECTURES::containsKey)) {
            return lues;
        }
        ResumeSante resume = dossierDeSante.resume(contexte, usager);
        declarees().stream().filter(source -> codes.contains(source.code())).forEach(source -> {
            String valeur = java.util.Objects.requireNonNullElse(LECTURES.get(source.code()).apply(resume), "");
            if (!valeur.isBlank()) {
                lues.put(source.code(), new OrigineDuPreremplissage(source.code(), source.libelle(), valeur, maintenant));
            }
        });
        return lues;
    }
}
