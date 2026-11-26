package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Le dossier de santé dans la chronologie unifiée (critère 3.6 du Devis, ADR-0042) : les sept sources de
 * {@link ConsulterLaChronologie} — problèmes, allergies, médication, consultations, mesures, alertes,
 * synthèses —, lues par le même code et sous les mêmes droits : la consultation du dossier et le titre
 * d'accès au dossier, portée d'équipe comprise.
 *
 * <p>La chronologie de santé reste la lecture de référence de ces rubriques; celle-ci la réutilise sans
 * la journaliser une seconde fois — la chronologie unifiée laisse sa propre trace.
 */
public class SanteAuDossier implements SourceDeLaChronologie {

    private static final Map<ConsulterLaChronologie.Nature, RubriqueDuDossier> RUBRIQUES = new EnumMap<>(Map.of(
            ConsulterLaChronologie.Nature.PROBLEME, RubriqueDuDossier.PROBLEME_DE_SANTE,
            ConsulterLaChronologie.Nature.ALLERGIE, RubriqueDuDossier.ALLERGIE,
            ConsulterLaChronologie.Nature.MEDICATION, RubriqueDuDossier.MEDICATION,
            ConsulterLaChronologie.Nature.CONSULTATION, RubriqueDuDossier.CONSULTATION,
            ConsulterLaChronologie.Nature.MESURE, RubriqueDuDossier.MESURE,
            ConsulterLaChronologie.Nature.ALERTE, RubriqueDuDossier.ALERTE,
            ConsulterLaChronologie.Nature.INTERPRETATION, RubriqueDuDossier.AIDE_A_L_INTERPRETATION));

    private final ConsulterLaChronologie lecture;
    private final PorteeDuDossier portee;

    public SanteAuDossier(ConsulterLaChronologie.Depots depots, PorteeDuDossier portee,
                          ConsulterLesReferentiels referentiels) {
        this.lecture = new ConsulterLaChronologie(depots, portee, referentiels);
        this.portee = portee;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("dossier-sante");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return EnumSet.copyOf(RUBRIQUES.values());
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte, usager));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager),
                () -> lecture.entrees(contexte, usager).stream().map(SanteAuDossier::element).toList());
    }

    /** Les sept volets entiers, sans les plafonds de l'écran (ADR-0130) : l'export du dossier les emporte tous. */
    @Override
    public List<ElementDeChronologie> tousLesElements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager),
                () -> lecture.toutesLesEntrees(contexte, usager).stream().map(SanteAuDossier::element).toList());
    }

        private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
    }

    private static ElementDeChronologie element(ConsulterLaChronologie.Entree entree) {
        return ElementDeChronologie.de(
                new ElementDeChronologie.Reference(entree.identifiant(), RUBRIQUES.get(entree.nature())),
                new ElementDeChronologie.Contenu(entree.titre(), entree.detail()),
                new ElementDeChronologie.Imputation(entree.auteur(), Optional.empty(), entree.survenueA(),
                        entree.saisieA()));
    }
}
