package ca.vinaitsolution.telesoin.application.mesure;

import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;

import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Unite;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sources tirées de la dernière mesure de chaque paramètre physiologique chiffré (« MESURE.POIDS »…).
 * La date de la donnée est l'instant de la prise : une valeur de la semaine dernière se lit comme
 * telle.
 */
public class SourcesDesMesures implements SourcesDuDossier {

    static final String PREFIXE = "MESURE.";

    /** Assez de mesures récentes pour retrouver chaque paramètre suivi sans charger tout l'historique. */
    private static final int MESURES_LUES = 200;

    private final DepotMesures mesures;

    public SourcesDesMesures(DepotMesures mesures) {
        this.mesures = mesures;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return Arrays.stream(Parametre.values())
                .filter(parametre -> parametre.uniteCanonique() != Unite.SANS_UNITE)
                .map(parametre -> new SourceDeclaree(PREFIXE + parametre.name(),
                        "Dernière mesure : %s (%s)".formatted(parametre.libelle(), parametre.uniteCanonique().symbole()),
                        TypeQuestion.NUMERIQUE))
                .toList();
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        List<SourceDeclaree> demandees = declarees().stream().filter(source -> codes.contains(source.code())).toList();
        if (demandees.isEmpty()) {
            return lues;
        }
        List<Mesure> recentes = mesures.dernieresMesures(contexte, usager, MESURES_LUES).stream()
                .sorted(Comparator.comparing(Mesure::priseA).reversed())
                .toList();
        for (SourceDeclaree source : demandees) {
            Parametre parametre = Parametre.valueOf(source.code().substring(PREFIXE.length()));
            recentes.stream().filter(mesure -> mesure.parametre() == parametre).findFirst().ifPresent(mesure ->
                    lues.put(source.code(), new OrigineDuPreremplissage(source.code(), source.libelle(),
                            mesure.valeur().stripTrailingZeros().toPlainString(), mesure.priseA())));
        }
        return lues;
    }
}
