package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Situation de saisie lue au dossier (critère 4.9) : la profession au profil de l'intervenante, ses
 * rôles au contexte d'autorisation, les services de son unité de rattachement (port d'attache, lot
 * A1), le territoire et les programmes de l'usager, et le contexte d'intervention déclaré.
 *
 * <p>Tout est rendu en <strong>codes</strong> de valeur, stables (ADR-0004) : c'est ce que les règles
 * d'applicabilité nomment.
 */
public class SituationDepuisLeDossier implements SituationsDeSaisie {

    /** Les ports lus, regroupés pour garder une signature courte. */
    public record Ports(DepotProfils profils, DepotPortsDAttache portsDAttache, DepotOrganisation organisation,
                        DepotRattachementsDesUsagers rattachements, ConsulterLesReferentiels referentiels) {
    }

    private final Ports ports;

    public SituationDepuisLeDossier(Ports ports) {
        this.ports = ports;
    }

    @Override
    public SituationDeSaisie situation(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       String contexteDIntervention) {
        IdentifiantEtablissement etablissement = contexte.etablissement();
        RattachementDeLUsager rattachement = ports.rattachements().deCes(contexte, List.of(usager)).stream()
                .findFirst().orElse(RattachementDeLUsager.aucun(usager, etablissement));
        return new SituationDeSaisie(profession(contexte),
                contexte.roles().stream().map(Role::name).collect(Collectors.toSet()),
                services(contexte),
                codes(etablissement, ReferentielsDeLOrganisation.PROGRAMME, rattachement.programmes()),
                rattachement.territoire(),
                contexteDeclare(etablissement, contexteDIntervention));
    }

    private Optional<String> profession(ContexteAutorisation contexte) {
        return ports.profils().parIdentifiant(contexte.identifiantUtilisateur(), contexte.etablissement())
                .flatMap(ProfilUtilisateur::profession)
                .map(profession -> resolveur(contexte.etablissement(), ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION)
                        .apply(profession).code());
    }

    private Set<String> services(ContexteAutorisation contexte) {
        return ports.portsDAttache().de(contexte, contexte.identifiantUtilisateur())
                .map(PortDAttache::codeUnite)
                .flatMap(unite -> ports.organisation().pointDeService(contexte, unite))
                .map(PointDeService::services)
                .map(services -> codes(contexte.etablissement(), ReferentielsDeLOrganisation.SERVICE_OFFERT, services))
                .orElse(Set.of());
    }

    /** Le contexte déclaré doit être une valeur active du référentiel; aucun contexte n'en est un aussi. */
    private Optional<String> contexteDeclare(IdentifiantEtablissement etablissement, String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        ValeurDeReferentiel valeur = ports.referentiels()
                .referentiel(etablissement, ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION)
                .parCode(code.trim())
                .filter(ValeurDeReferentiel::active)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.questionnaire.contexte-intervention-actif-etablissement",
                        "« {{code}} » n'est pas un contexte d'intervention actif de l'établissement.",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        return Optional.of(valeur.code());
    }

    private Set<String> codes(IdentifiantEtablissement etablissement, String type,
                              Collection<IdentifiantValeur> valeurs) {
        if (valeurs.isEmpty()) {
            return Set.of();
        }
        Function<IdentifiantValeur, ValeurDeReferentiel> resoudre = resolveur(etablissement, type);
        return valeurs.stream().map(resoudre).map(ValeurDeReferentiel::code).collect(Collectors.toSet());
    }

    private Function<IdentifiantValeur, ValeurDeReferentiel> resolveur(IdentifiantEtablissement etablissement,
                                                                       String type) {
        return ports.referentiels().resolveur(etablissement, type);
    }
}
