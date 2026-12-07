package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA du registre des usagers. */
@Repository
public class DepotUsagersJpa implements DepotUsagers {

    private final Repositories.UsagerRepository usagers;

    public DepotUsagersJpa(Repositories.UsagerRepository usagers) {
        this.usagers = usagers;
    }

    @Override
    @Transactional
    public void enregistrer(Usager usager) {
        UsagerJpa entite = usagers.findById(usager.identifiant().valeur()).orElseGet(UsagerJpa::new);
        entite.setIdentifiant(usager.identifiant().valeur());
        entite.setEtablissement(usager.etablissement().code());
        entite.setNam(usager.nam().valeur());
        entite.setNom(usager.nom());
        entite.setPrenom(usager.prenom());
        entite.setDateDeNaissance(usager.dateDeNaissance());
        entite.setTelephone(usager.telephone().orElse(null));
        entite.setCourriel(usager.courriel().orElse(null));
        entite.setSource(usager.source());
        entite.setCreeA(usager.creeA());
        entite.setCreePar(usager.creePar());
        entite.setModifieA(usager.modifieA().orElse(null));
        usagers.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Usager> parIdentifiant(ContexteAutorisation contexte,
                                           IdentifiantUsager identifiant) {
        return usagers.findByIdentifiantAndEtablissement(identifiant.valeur(),
                contexte.etablissement().code()).map(DepotUsagersJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Usager> parNam(ContexteAutorisation contexte, NumeroAssuranceMaladie nam) {
        return usagers.findByNamAndEtablissement(nam.valeur(), contexte.etablissement().code())
                .map(DepotUsagersJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Usager> rechercher(ContexteAutorisation contexte, String terme,
                                   Pagination pagination) {
        // « % » n'exclut rien : c'est la valeur neutre du critère textuel, comme pour la cohorte.
        String motif = terme == null || terme.isBlank() ? "%" : "%" + PliageDesAccents.plier(terme.trim()) + "%";

        var resultat = usagers.rechercher(contexte.etablissement().code(), motif,
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

        return Page.de(resultat.getContent().stream().map(DepotUsagersJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination,
                                   Restriction restriction) {
        // « in () » n'est pas du SQL valable partout : sans usager visé, « hors d'eux » est la recherche
        // entière, et « parmi eux » ne trouve rien.
        if (restriction.usagers().isEmpty()) {
            return restriction.parmi() ? Page.de(List.of(), pagination, 0) : rechercher(contexte, terme, pagination);
        }
        String motif = terme == null || terme.isBlank() ? "%" : "%" + PliageDesAccents.plier(terme.trim()) + "%";
        List<UUID> visees = restriction.usagers().stream().map(IdentifiantUsager::valeur).toList();
        PageRequest page = PageRequest.of(pagination.numeroPage(), pagination.taillePage());
        var resultat = restriction.parmi()
                ? usagers.rechercherParmi(contexte.etablissement().code(), motif, visees, page)
                : usagers.rechercherHors(contexte.etablissement().code(), motif, visees, page);
        return Page.de(resultat.getContent().stream().map(DepotUsagersJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Usager> parIdentifiants(ContexteAutorisation contexte,
                                        Collection<IdentifiantUsager> identifiants) {
        if (identifiants.isEmpty()) {
            // « in () » n'est pas du SQL valable partout, et interroger pour rien coûte un
            // aller-retour à chaque page vide.
            return List.of();
        }
        return usagers.findByEtablissementAndIdentifiantIn(contexte.etablissement().code(),
                        identifiants.stream().map(IdentifiantUsager::valeur).toList()).stream()
                .map(DepotUsagersJpa::versDomaine)
                .toList();
    }

    private static Usager versDomaine(UsagerJpa entite) {
        return Usager.reconstituer(
                new IdentifiantUsager(entite.getIdentifiant()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                new Usager.Identite(new NumeroAssuranceMaladie(entite.getNam()), entite.getNom(),
                        entite.getPrenom(), entite.getDateDeNaissance(), entite.getTelephone(),
                        entite.getCourriel()),
                entite.getSource(), entite.getCreeA(), entite.getCreePar(), entite.getModifieA());
    }
}
