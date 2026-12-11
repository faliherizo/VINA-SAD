package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.organisation.ParametresLocaux;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les paramètres d'un module lus au lieu de ce qu'ils règlent (critère 1.3 du Devis; US-613, ADR-0214).
 *
 * <p>Trois objets situent un paramètre du soutien à domicile : une <strong>équipe</strong>, par l'unité dont elle
 * relève; une <strong>intervenante</strong>, par son port d'attache; un <strong>usager</strong>, par son territoire de
 * résidence. Le lieu trouvé se résout ensuite comme partout (ADR-0024) : unité, puis territoire, puis établissement,
 * puis défaut du module. Un objet qu'on ne sait pas situer — équipe sans unité connue, intervenante sans port
 * d'attache, usager non rattaché — lit la valeur de l'établissement : on ne lui prête aucun lieu.
 *
 * <p>Vit avec l'usager parce que c'est le module le plus haut dont elle lit les ports : le rattachement des usagers,
 * au-dessus de la structure de l'organisation.
 */
public class ParametresAuLieu {

    private final ParametresDesLieux parametres;
    private final DepotOrganisation organisation;
    private final DepotPortsDAttache ports;
    private final DepotRattachementsDesUsagers rattachements;

    public ParametresAuLieu(ParametresDesLieux parametres, DepotOrganisation organisation, DepotPortsDAttache ports,
                            DepotRattachementsDesUsagers rattachements) {
        this.parametres = parametres;
        this.organisation = organisation;
        this.ports = ports;
        this.rattachements = rattachements;
    }

    /** Ce qui vaut pour tout l'établissement, quel que soit le lieu. */
    public ConfigurationDeModule deLEtablissement(IdentifiantEtablissement etablissement, String module) {
        return parametres.enVigueur(etablissement, module, Optional.empty());
    }

    /** Au lieu de l'équipe : l'unité dont elle relève, et le territoire de celle-ci. */
    public ConfigurationDeModule deLEquipe(ContexteAutorisation contexte, String module, IdentifiantEquipe equipe) {
        Optional<Localisation> lieu = organisation.equipe(contexte, equipe)
                .map(Equipe::codePointDeService).flatMap(code -> uniteDe(contexte, code));
        return parametres.enVigueur(contexte.etablissement(), module, lieu);
    }

    /** Au port d'attache de l'intervenante : l'unité d'où elle part. */
    public ConfigurationDeModule deLIntervenant(ContexteAutorisation contexte, String module, String intervenant) {
        Optional<Localisation> lieu = ports.de(contexte, intervenant).map(PortDAttache::codeUnite)
                .flatMap(code -> uniteDe(contexte, code));
        return parametres.enVigueur(contexte.etablissement(), module, lieu);
    }

    /** Au territoire de résidence de l'usager. */
    public ConfigurationDeModule deLUsager(ContexteAutorisation contexte, String module, IdentifiantUsager usager) {
        return desUsagers(contexte, module, List.of(usager)).get(usager);
    }

    /**
     * Au territoire de chacun de ces usagers, en une lecture des paramètres et une des rattachements : une page de la
     * file des alertes en compte jusqu'à vingt-cinq.
     */
    public Map<IdentifiantUsager, ConfigurationDeModule> desUsagers(ContexteAutorisation contexte, String module,
                                                                    Collection<IdentifiantUsager> usagers) {
        ParametresLocaux locaux = parametres.charger(contexte.etablissement(), module);
        LocalDate jour = parametres.aujourdHui(contexte.etablissement());
        Map<IdentifiantUsager, Optional<String>> territoires = rattachements.deCes(contexte, usagers).stream()
                .collect(Collectors.toMap(RattachementDeLUsager::usager, RattachementDeLUsager::territoire));
        Function<Optional<String>, ConfigurationDeModule> auTerritoire = territoire -> territoire
                .map(code -> locaux.enVigueurLe(jour, Localisation.duTerritoire(code)))
                .orElseGet(() -> locaux.deLEtablissement().enVigueurLe(jour));
        Map<IdentifiantUsager, ConfigurationDeModule> resultat = new LinkedHashMap<>();
        usagers.forEach(usager -> resultat.put(usager,
                auTerritoire.apply(territoires.getOrDefault(usager, Optional.empty()))));
        return resultat;
    }

    private Optional<Localisation> uniteDe(ContexteAutorisation contexte, String code) {
        return organisation.pointDeService(contexte, code).map(Localisation::deLUnite);
    }
}
