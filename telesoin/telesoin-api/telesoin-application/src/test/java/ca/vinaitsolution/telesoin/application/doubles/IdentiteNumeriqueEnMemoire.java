package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * L'identité numérique citoyenne en mémoire (US-649, ADR-0264) : les fournisseurs déclarés, les liaisons — avec les
 * deux unicités que la base porte — et un fournisseur simulé qui atteste, pour un code, l'identité qu'un essai lui a
 * dictée. Partagé par les essais unitaires, les contrats et les scénarios BDD.
 */
public class IdentiteNumeriqueEnMemoire implements DepotFederationsCitoyennes, DepotLiaisonsALIdentiteNumerique {

    private final Map<String, FederationCitoyenne> federations = new TreeMap<>();
    private final List<LiaisonALIdentiteNumerique> liaisons = new ArrayList<>();

    /** Ce que le fournisseur simulé atteste, par code d'autorisation; un code inconnu est refusé. */
    public final Map<String, IdentiteAttestee> attestations = new HashMap<>();

    @Override
    public Optional<FederationCitoyenne> de(IdentifiantEtablissement etablissement) {
        return Optional.ofNullable(federations.get(etablissement.code()));
    }

    @Override
    public List<FederationCitoyenne> actives() {
        return federations.values().stream().filter(FederationCitoyenne::active)
                .sorted(Comparator.comparing(federation -> federation.etablissement().code())).toList();
    }

    @Override
    public void enregistrer(FederationCitoyenne federation) {
        federations.put(federation.etablissement().code(), federation);
    }

    @Override
    public Optional<LiaisonALIdentiteNumerique> duSujet(IdentifiantEtablissement etablissement,
                                                        SujetInstitutionnel sujet) {
        return liaisons.stream().filter(l -> l.etablissement().equals(etablissement) && l.sujet().equals(sujet))
                .findFirst();
    }

    @Override
    public Optional<LiaisonALIdentiteNumerique> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                         String compte) {
        return liaisons.stream().filter(l -> l.etablissement().equals(etablissement)
                && l.sujet().emetteur().equals(emetteur) && l.compte().equals(compte)).findFirst();
    }

    @Override
    public void lier(LiaisonALIdentiteNumerique liaison) {
        if (duSujet(liaison.etablissement(), liaison.sujet()).isPresent()
                || duCompte(liaison.etablissement(), liaison.sujet().emetteur(), liaison.compte()).isPresent()) {
            throw new IllegalStateException("liaison en double, refusée comme par l'index unique de la base");
        }
        liaisons.add(liaison);
    }

    public List<LiaisonALIdentiteNumerique> liaisons() {
        return List.copyOf(liaisons);
    }

    /** Le fournisseur simulé : injoignable si l'hôte de l'émetteur commence par « panne ». */
    public ProtocoleDeFederation fournisseur() {
        return new ProtocoleDeFederation() {
            @Override
            public String adresseDAutorisation(ConfigurationDeFederation configuration, DemandeDeFederation demande) {
                if (configuration.emetteur().getHost().startsWith("panne")) {
                    throw new AttestationRefusee(AttestationRefusee.Motif.FOURNISSEUR_INJOIGNABLE);
                }
                return configuration.emetteur() + "/autoriser?state=" + demande.etat();
            }

            @Override
            public IdentiteAttestee attester(ConfigurationDeFederation configuration, DemandeDeFederation demande,
                                             String code) {
                return Optional.ofNullable(attestations.get(code))
                        .orElseThrow(() -> new AttestationRefusee(AttestationRefusee.Motif.SIGNATURE_INVALIDE));
            }
        };
    }
}
