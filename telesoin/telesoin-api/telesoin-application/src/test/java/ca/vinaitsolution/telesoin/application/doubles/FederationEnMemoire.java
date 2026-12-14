package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Fournisseurs d'identités déclarés et liaisons institutionnelles en mémoire, pour les essais (ADR-0158, ADR-0261). */
public class FederationEnMemoire implements DepotConfigurationsDeFederation, DepotLiaisonsInstitutionnelles {

    private final Map<String, ConfigurationDeFederation> configurations = new TreeMap<>();
    private final List<LiaisonInstitutionnelle> liaisons = new ArrayList<>();

    @Override
    public Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement) {
        return Optional.ofNullable(configurations.get(etablissement.code()));
    }

    @Override
    public List<ConfigurationDeFederation> actives() {
        return configurations.values().stream().filter(ConfigurationDeFederation::active).toList();
    }

    @Override
    public void enregistrer(ConfigurationDeFederation configuration) {
        configurations.put(configuration.etablissement().code(), configuration);
    }

    @Override
    public Optional<LiaisonInstitutionnelle> duSujet(IdentifiantEtablissement etablissement,
                                                     SujetInstitutionnel sujet) {
        return liaisons.stream().filter(l -> l.etablissement().equals(etablissement) && l.designe(sujet)).findFirst();
    }

    @Override
    public Optional<LiaisonInstitutionnelle> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                      String compte) {
        return liaisons.stream().filter(l -> l.etablissement().equals(etablissement)
                && l.sujet().emetteur().equals(emetteur) && l.compte().equals(compte)).findFirst();
    }

    @Override
    public Optional<LiaisonInstitutionnelle> deLObjet(IdentifiantEtablissement etablissement, String emetteur,
                                                      String objet) {
        return liaisons.stream().filter(l -> l.etablissement().equals(etablissement)
                && l.sujet().emetteur().equals(emetteur) && objet.equals(l.objet())).findFirst();
    }

    @Override
    public void lier(LiaisonInstitutionnelle liaison) {
        liaisons.add(liaison);
    }
}
