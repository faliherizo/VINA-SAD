package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Les établissements auxquels l'usager peut adresser une demande d'accès (US-650, ADR-0244) : ceux en service. Leur
 * liste est publique — c'est celle des organismes qui offrent le portail, déjà nommés sur leurs propres sites —, et
 * ne dit rien d'aucun usager.
 */
public class EtablissementsDesDemandesDAcces {

    private final DepotEtablissements etablissements;

    /** Un établissement tel que le formulaire public le propose. */
    public record VueEtablissement(String code, String nom) {
    }

    public EtablissementsDesDemandesDAcces(DepotEtablissements etablissements) {
        this.etablissements = etablissements;
    }

    /** Les établissements en service, par nom. */
    public List<VueEtablissement> enService() {
        return etablissements.tous().stream().filter(Etablissement::actif)
                .sorted(Comparator.comparing(Etablissement::nom))
                .map(etablissement -> new VueEtablissement(etablissement.identifiant().code(), etablissement.nom()))
                .toList();
    }

    /** L'établissement en service sous ce code; vide pour un code inconnu, mal formé ou hors service. */
    public Optional<IdentifiantEtablissement> enServiceSous(String code) {
        return enService().stream().filter(etablissement -> etablissement.code().equals(code)).findFirst()
                .map(etablissement -> new IdentifiantEtablissement(etablissement.code()));
    }
}
