package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur.LieuDeVie;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Sources tirées du milieu de vie de l'usager (addenda 1, Q15; critère 4.4; US-614, ADR-0217) : le milieu où il vit le
 * jour de la lecture — domicile, RPA, RI… avec la ressource qui l'héberge — et l'adresse où l'on intervient.
 *
 * <p>Lu par le port de lecture {@link MilieuxDeVieEnVigueur}, celui que la planification emprunte déjà : aucune table du
 * module « usager » n'est lue d'ici, et la famille est rangée avec le catalogue, le module des questionnaires requérant
 * celui des usagers. Le jour est celui de la lecture au calendrier de l'établissement — à 23 h 30 à
 * Gaspé, un déménagement du lendemain ne vaut pas encore. La date de la donnée est le premier jour du milieu.
 */
public class SourcesDuMilieuDeVie implements SourcesDuDossier {

    public static final String MILIEU_DE_VIE = "USAGER.MILIEU_DE_VIE";
    public static final String ADRESSE_DU_MILIEU = "USAGER.ADRESSE_DU_MILIEU_DE_VIE";

    private static final Map<String, Function<LieuDeVie, String>> LECTURES = Map.of(
            MILIEU_DE_VIE, LieuDeVie::milieu,
            ADRESSE_DU_MILIEU, LieuDeVie::adresse);

    private final MilieuxDeVieEnVigueur milieux;
    private final CalendrierDesEtablissements calendrier;

    public SourcesDuMilieuDeVie(MilieuxDeVieEnVigueur milieux, CalendrierDesEtablissements calendrier) {
        this.milieux = milieux;
        this.calendrier = calendrier;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(MILIEU_DE_VIE, "Milieu de vie en vigueur (dossier de l'usager)", TypeQuestion.TEXTE),
                new SourceDeclaree(ADRESSE_DU_MILIEU, "Adresse du milieu de vie en vigueur (dossier de l'usager)",
                        TypeQuestion.TEXTE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        ZoneId fuseau = calendrier.horlogeDe(contexte.etablissement()).getZone();
        Optional<LieuDeVie> lieu = codes.stream().anyMatch(LECTURES::containsKey)
                ? milieux.le(contexte, usager, maintenant.atZone(fuseau).toLocalDate()) : Optional.empty();
        lieu.ifPresent(enVigueur -> declarees().stream().filter(source -> codes.contains(source.code()))
                .forEach(source -> lues.put(source.code(), OrigineDuPreremplissage.extrait(source.code(),
                        source.libelle(), LECTURES.get(source.code()).apply(enVigueur),
                        enVigueur.depuis().atStartOfDay(fuseau).toInstant()))));
        return lues;
    }
}
