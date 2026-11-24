package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.domain.identite.AnnuaireDesAdministrateurs;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des comptes d'accès. */
@Repository
public class DepotComptesJpa implements DepotComptes, AnnuaireDesAdministrateurs,
        ca.vinaitsolution.telesoin.domain.tenant.CompteurDeLicences {

    private final Repositories.CompteRepository comptes;

    private final CloisonnementDeLaBase cloisonnement;

    public DepotComptesJpa(Repositories.CompteRepository comptes, CloisonnementDeLaBase cloisonnement) {
        this.comptes = comptes;
        this.cloisonnement = cloisonnement;
    }

    /**
     * L'identifiant est unique sur toute la plateforme : sa disponibilité se vérifie hors cloisonnement, nommément, et
     * ne rend qu'un booléen (ADR-0090).
     */
    @Override
    public boolean identifiantDeConnexionPris(String identifiant) {
        String cle = identifiant == null ? "" : identifiant.trim().toLowerCase();
        return cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE, () -> comptes.existsById(cle));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant) {
        return comptes.findById(identifiant == null ? "" : identifiant.trim().toLowerCase())
                .map(DepotComptesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                                    IdentifiantEtablissement etablissement) {
        // Le cloisonnement s'applique ici comme partout : on ne lit que son propre établissement,
        // quelle que soit la valeur demandée.
        contexte.exigerMemeEtablissement(etablissement);
        return comptes.findByEtablissementOrderByNomAffichageAsc(etablissement.code()).stream()
                .map(DepotComptesJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompteUtilisateur> administrateursDe(IdentifiantEtablissement etablissement) {
        return comptes.findByEtablissementOrderByNomAffichageAsc(etablissement.code()).stream()
                .map(DepotComptesJpa::versDomaine)
                .filter(compte -> compte.roles().contains(Role.ROLE_TS_ADMINISTRATION))
                .toList();
    }

    /** DYN-SA-08 : comptes actifs dont un rôle consomme une licence d'intervenant. */
    @Override
    @Transactional(readOnly = true)
    public long consommees(IdentifiantEtablissement etablissement) {
        return comptes.findByEtablissementOrderByNomAffichageAsc(etablissement.code()).stream()
                .map(DepotComptesJpa::versDomaine)
                .filter(CompteUtilisateur::estActif)
                .filter(compte -> compte.roles().stream().anyMatch(Role::consommeUneLicenceDIntervenant))
                .count();
    }

    @Override
    @Transactional
    public void enregistrer(CompteUtilisateur compte) {
        CompteJpa entite = comptes.findById(compte.identifiant()).orElseGet(CompteJpa::new);
        entite.setIdentifiant(compte.identifiant());
        entite.setIdentifiantMetier(compte.identifiantMetier());
        entite.setEtablissement(compte.etablissement().code());
        entite.setNomAffichage(compte.nomAffichage());
        entite.setEmpreinteMotDePasse(compte.empreinteMotDePasse());
        entite.setActif(compte.estActif());
        entite.setEchecsConsecutifs(compte.echecsConsecutifs());
        entite.setVerrouilleJusqua(compte.verrouilleJusqua().orElse(null));
        entite.setDerniereConnexion(compte.derniereConnexion().orElse(null));
        entite.setMotDePasseAChanger(compte.motDePasseAChanger());
        entite.setCreeeA(compte.creeA());
        entite.setRoles(compte.roles().stream().map(Role::name)
                .collect(Collectors.toCollection(LinkedHashSet::new)));
        comptes.save(entite);
    }

    private static CompteUtilisateur versDomaine(CompteJpa entite) {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        for (String code : entite.getRoles()) {
            // Un rôle retiré du code après avoir été attribué ne doit pas empêcher la lecture du
            // compte : il est simplement ignoré, et l'utilisateur n'en dispose plus.
            try {
                roles.add(Role.valueOf(code));
            } catch (IllegalArgumentException roleDisparu) {
                continue;
            }
        }

        return CompteUtilisateur.reconstituer(entite.getIdentifiant(),
                entite.getIdentifiantMetier(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getNomAffichage(),
                roles, entite.getCreeeA(),
                new CompteUtilisateur.EtatPersiste(entite.getEmpreinteMotDePasse(),
                        entite.isActif(), entite.getEchecsConsecutifs(),
                        entite.getVerrouilleJusqua(), entite.getDerniereConnexion(),
                        entite.isMotDePasseAChanger()));
    }
}
