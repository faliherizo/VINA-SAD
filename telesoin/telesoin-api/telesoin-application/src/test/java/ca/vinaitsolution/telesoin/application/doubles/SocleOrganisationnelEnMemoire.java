package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Dépôts en mémoire du socle organisationnel (ADR-0024), fidèles à leurs ports : cloisonnés par
 * établissement, et l'historique des surcharges en ajout seul.
 */
public final class SocleOrganisationnelEnMemoire {

    private SocleOrganisationnelEnMemoire() {
    }

    public static final class Ports implements DepotPortsDAttache {

        private final Map<String, PortDAttache> contenu = new LinkedHashMap<>();

        @Override
        public void enregistrer(PortDAttache port) {
            contenu.put(port.etablissement().code() + "/" + port.intervenant(), port);
        }

        @Override
        public void retirer(ContexteAutorisation contexte, String intervenant) {
            contenu.remove(contexte.etablissement().code() + "/" + intervenant);
        }

        @Override
        public Optional<PortDAttache> de(ContexteAutorisation contexte, String intervenant) {
            return Optional.ofNullable(contenu.get(contexte.etablissement().code() + "/" + intervenant));
        }

        @Override
        public List<PortDAttache> tous(ContexteAutorisation contexte) {
            return contenu.values().stream()
                    .filter(port -> port.etablissement().equals(contexte.etablissement())).toList();
        }

        @Override
        public Map<String, Long> intervenantsParUnite(ContexteAutorisation contexte) {
            Map<String, Long> parUnite = new TreeMap<>();
            tous(contexte).forEach(port -> parUnite.merge(port.codeUnite(), 1L, Long::sum));
            return parUnite;
        }
    }

    public static final class Surcharges implements DepotSurchargesDeParametres {

        private final List<IdentifiantEtablissement> etablissements = new ArrayList<>();
        private final List<SurchargeDeParametre> contenu = new ArrayList<>();

        @Override
        public List<SurchargeDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
            List<SurchargeDeParametre> retenues = new ArrayList<>();
            for (int i = 0; i < contenu.size(); i++) {
                if (etablissements.get(i).equals(etablissement) && contenu.get(i).module().equals(module)) {
                    retenues.add(contenu.get(i));
                }
            }
            return retenues;
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeParametre surcharge) {
            etablissements.add(etablissement);
            contenu.add(surcharge);
        }
    }

    public static final class Rattachements implements DepotRattachementsDesUsagers {

        private final Map<IdentifiantUsager, RattachementDeLUsager> contenu = new LinkedHashMap<>();

        @Override
        public void enregistrer(RattachementDeLUsager rattachement) {
            contenu.put(rattachement.usager(), rattachement);
        }

        @Override
        public List<RattachementDeLUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
            return contenu.values().stream()
                    .filter(rattachement -> rattachement.etablissement().equals(contexte.etablissement()))
                    .filter(rattachement -> usagers.contains(rattachement.usager())).toList();
        }

        @Override
        public Map<String, Long> usagersParTerritoire(ContexteAutorisation contexte) {
            Map<String, Long> parTerritoire = new TreeMap<>();
            deCes(contexte, contenu.keySet()).forEach(rattachement -> rattachement.territoire()
                    .ifPresent(territoire -> parTerritoire.merge(territoire, 1L, Long::sum)));
            return parTerritoire;
        }

        @Override
        public Map<String, Map<IdentifiantValeur, Long>> usagersParTerritoireEtProgramme(ContexteAutorisation contexte) {
            Map<String, Map<IdentifiantValeur, Long>> repartition = new TreeMap<>();
            deCes(contexte, contenu.keySet()).forEach(rattachement -> rattachement.territoire()
                    .ifPresent(territoire -> rattachement.programmes().forEach(programme -> repartition
                            .computeIfAbsent(territoire, cle -> new HashMap<>()).merge(programme, 1L, Long::sum))));
            return repartition;
        }
    }
}
