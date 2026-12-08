package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.LimitationAuTerritoire;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * La borne territoriale tirée du paramètre d'établissement {@value #ACCES_LIMITE_AU_TERRITOIRE} du
 * module « usager » (QR-06, US-600, ADR-0197), éteint par défaut.
 *
 * <p>Le réglage est lu à chaque requête, à sa date d'effet (DYN-05) : l'allumer ou l'éteindre vaut dès
 * le jour choisi, sans redémarrage ni session à rouvrir. Éteint, il ne coûte qu'une lecture de
 * paramètre — ni port d'attache ni rattachement ne sont lus.
 *
 * <p>Les territoires de la personne sont ceux de son port d'attache et des points de service de ses
 * équipes actives : une intervenante qui prête main-forte à l'équipe d'un CLSC voisin lit les usagers
 * de ce territoire-là aussi, puisque l'équipe les lui confie.
 */
public class BorneTerritorialeParReglage implements BorneTerritorialeDuDossier {

    public static final String MODULE = "usager";
    public static final String ACCES_LIMITE_AU_TERRITOIRE = "accesAuDossierLimiteAuTerritoire";

    /** Ce que la borne lit : le réglage, la structure, les ports d'attache et les rattachements. */
    public record Sources(ParametresDEtablissement parametres, DepotOrganisation organisation,
                          DepotPortsDAttache ports, DepotRattachementsDesUsagers rattachements) {
    }

    private final Sources sources;

    public BorneTerritorialeParReglage(Sources sources) {
        this.sources = sources;
    }

    /** Le paramètre que le module « usager » déclare : éteint par défaut (AD-05). */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.booleen(ACCES_LIMITE_AU_TERRITOIRE, false);
    }

    @Override
    public void exiger(ContexteAutorisation contexte, IdentifiantUsager usager) {
        LimitationAuTerritoire limitation = new LimitationAuTerritoire(sources.parametres()
                .enVigueur(contexte.etablissement(), MODULE).booleen(ACCES_LIMITE_AU_TERRITOIRE));
        if (limitation.active()) {
            limitation.exiger(territoiresDe(contexte), territoireDe(contexte, usager));
        }
    }

    private Set<String> territoiresDe(ContexteAutorisation contexte) {
        String personne = contexte.identifiantUtilisateur();
        Stream<String> port = sources.ports().de(contexte, personne).map(PortDAttache::codeUnite).stream();
        Stream<String> equipes = sources.organisation().equipesDe(contexte, personne).stream()
                .filter(Equipe::estActive)
                .map(Equipe::codePointDeService);
        return Stream.concat(port, equipes)
                .distinct()
                .flatMap(code -> sources.organisation().pointDeService(contexte, code).stream())
                .map(PointDeService::codeTerritoire)
                .collect(Collectors.toUnmodifiableSet());
    }

    private Optional<String> territoireDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return sources.rattachements().deCes(contexte, List.of(usager)).stream()
                .findFirst()
                .flatMap(RattachementDeLUsager::territoire);
    }
}
