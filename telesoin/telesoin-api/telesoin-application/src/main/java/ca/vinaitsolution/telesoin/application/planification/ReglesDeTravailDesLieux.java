package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.planification.ReglesDeTravail;
import java.util.Optional;

/**
 * Les règles de travail lues dans les paramètres du module « planification » (US-583, ADR-0185), au lieu de l'équipe
 * responsable de l'occurrence : la valeur de son unité, sinon de son territoire, sinon de l'établissement (ADR-0024).
 * C'est la portée « groupe » des conventions : une unité qui suit une autre convention fixe ses propres seuils. Une
 * équipe dont l'unité est inconnue lit ceux de l'établissement. Zéro, la valeur par défaut, veut dire « pas de
 * règle ».
 */
public final class ReglesDeTravailDesLieux implements ReglesDeTravailEnVigueur {

    public static final String REPOS_MINIMAL = "regleReposMinimalHeures";
    public static final String HEURES_PAR_JOUR = "regleHeuresMaximalesParJour";
    public static final String HEURES_PAR_SEMAINE = "regleHeuresMaximalesParSemaine";

    private final ParametresDesLieux lieux;
    private final DepotOrganisation organisation;

    public ReglesDeTravailDesLieux(ParametresDesLieux lieux, DepotOrganisation organisation) {
        this.lieux = lieux;
        this.organisation = organisation;
    }

    @Override
    public ReglesDeTravail pour(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        String module = RegleDesConflitsDeLEtablissement.MODULE;
        Optional<Localisation> lieu = organisation.equipe(contexte, equipe).map(Equipe::codePointDeService)
                .flatMap(code -> organisation.pointDeService(contexte, code)).map(Localisation::deLUnite);
        ConfigurationDeModule configuration = lieu
                .map(trouve -> lieux.enVigueur(contexte.etablissement(), module, trouve))
                .orElseGet(() -> lieux.charger(contexte.etablissement(), module).deLEtablissement()
                        .enVigueurLe(lieux.aujourdHui(contexte.etablissement())));
        return ReglesDeTravail.enHeures(heures(configuration, REPOS_MINIMAL), heures(configuration, HEURES_PAR_JOUR),
                heures(configuration, HEURES_PAR_SEMAINE));
    }

    private static long heures(ConfigurationDeModule configuration, String cle) {
        return configuration.valeur(cle).map(Long::parseLong).orElse(0L);
    }
}
