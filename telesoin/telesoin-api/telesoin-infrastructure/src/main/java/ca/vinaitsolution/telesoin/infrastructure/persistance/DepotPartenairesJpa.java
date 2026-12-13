package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA du répertoire des partenaires (critères 8.1 à 8.3; ADR-0047, Liquibase 092; ADR-0229). Une fiche se
 * tient en versions, chacune avec ses territoires, services et responsables; rien ne se réécrit. Un rattachement de
 * compte reçoit son retrait une fois, sous condition — et la base, sur PostgreSQL, refuse toute autre réécriture.
 */
@Repository
public class DepotPartenairesJpa implements DepotPartenaires {

    private final PartenairesRepository partenaires;
    private final FichesDesPartenaires fiches;
    private final EntentesDesPartenaires ententes;
    private final ComptesDePartenairesRepository comptes;

    public DepotPartenairesJpa(PartenairesRepository partenaires, FichesDesPartenaires fiches,
                               EntentesDesPartenaires ententes, ComptesDePartenairesRepository comptes) {
        this.partenaires = partenaires;
        this.fiches = fiches;
        this.ententes = ententes;
        this.comptes = comptes;
    }

    @Override
    @Transactional
    public void inscrire(Partenaire partenaire) {
        partenaires.saveAndFlush(PartenaireJpa.de(partenaire));
        fiches.ecrire(partenaire.identifiant(), partenaire.etablissement(), partenaire.versions().getFirst());
    }

    /**
     * Le partenaire est verrouillé avant que l'existence de la version ne soit vérifiée : de deux ajouts simultanés
     * du même rang, le second attend le premier, puis n'écrit rien.
     */
    @Override
    @Transactional
    public boolean ajouterUneVersion(UUID partenaire, Partenaire.Version version) {
        PartenaireJpa verrouille = partenaires.verrouiller(partenaire)
                .orElseThrow(() -> new EmptyResultDataAccessException("Partenaire introuvable", 1));
        return fiches.ecrire(partenaire, verrouille.etablissement(), version);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Partenaire> partenaire(ContexteAutorisation contexte, UUID identifiant) {
        return fiches.lire(contexte.etablissement(), identifiant).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Partenaire> partenaires(ContexteAutorisation contexte) {
        return fiches.lire(contexte.etablissement(), null);
    }

    @Override
    @Transactional
    public void inscrireUneEntente(EntenteDePartenariat entente) {
        ententes.inscrire(entente);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntenteDePartenariat> ententes(ContexteAutorisation contexte, UUID partenaire) {
        return ententes.duPartenaire(contexte.etablissement().code(), partenaire);
    }

    @Override
    @Transactional
    public void rattacher(CompteDePartenaire compte) {
        comptes.saveAndFlush(CompteDePartenaireJpa.de(compte));
    }

    @Override
    @Transactional
    public boolean retirer(CompteDePartenaire retire) {
        return comptes.retirer(retire.etablissement().code(), retire.identifiant(), retire.retrait().orElseThrow())
                == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompteDePartenaire> comptes(ContexteAutorisation contexte, UUID partenaire) {
        return comptes.findByEtablissementAndPartenaireOrderByRattacheLeDescIdentifiantAsc(
                contexte.etablissement().code(), partenaire).stream().map(CompteDePartenaireJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompteDePartenaire> rattachementActif(ContexteAutorisation contexte, String compte) {
        return comptes.findFirstByEtablissementAndCompteAndRetireParIsNullOrderByRattacheLeDesc(
                contexte.etablissement().code(), compte).map(CompteDePartenaireJpa::versDomaine);
    }
}
