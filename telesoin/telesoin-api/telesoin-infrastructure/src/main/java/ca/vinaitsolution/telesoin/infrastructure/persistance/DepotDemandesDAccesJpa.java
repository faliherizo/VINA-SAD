package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.CourrielDeclare;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaDemandeDAcces;
import ca.vinaitsolution.telesoin.domain.usager.IdentiteDeclaree;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeRejet;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA de la file des demandes d'accès au portail (US-650, ADR-0244), cloisonné par établissement. */
@Repository
public class DepotDemandesDAccesJpa implements DepotDemandesDAcces {

    private static final String EN_ATTENTE = EtatDeLaDemandeDAcces.EN_ATTENTE.name();

    private final DemandesDAccesAuPortailRepository repository;

    public DepotDemandesDAccesJpa(DemandesDAccesAuPortailRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(DemandeDAccesAuPortail demande) {
        repository.save(versLigne(demande));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DemandeDAccesAuPortail> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return repository.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotDemandesDAccesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DemandeDAccesAuPortail> enAttente(ContexteAutorisation contexte, Instant maintenant,
                                                  Pagination pagination) {
        var lues = repository.findByEtablissementAndEtatAndEcheanceAfterOrderByRecueAAscIdentifiantAsc(
                contexte.etablissement().code(), EN_ATTENTE, maintenant,
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(lues.getContent().stream().map(DepotDemandesDAccesJpa::versDomaine).toList(), pagination,
                lues.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeDAccesAuPortail> aExaminer(IdentifiantEtablissement etablissement) {
        return repository.findByEtablissementAndEtatAndExamineeAIsNullOrderByRecueAAscIdentifiantAsc(
                etablissement.code(), EN_ATTENTE).stream().map(DepotDemandesDAccesJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public int epurer(IdentifiantEtablissement etablissement, Instant maintenant) {
        return repository.deleteEchues(etablissement.code(), maintenant);
    }

    private static DemandeDAccesAuPortailJpa versLigne(DemandeDAccesAuPortail demande) {
        DemandeDAccesAuPortailJpa ligne = new DemandeDAccesAuPortailJpa();
        ligne.setIdentifiant(demande.identifiant());
        ligne.setEtablissement(demande.etablissement().code());
        DemandeDAccesAuPortail.Saisie saisie = demande.saisie();
        ligne.setPrenom(saisie.identite().prenom());
        ligne.setNom(saisie.identite().nom());
        ligne.setDateDeNaissance(saisie.identite().dateDeNaissance());
        ligne.setCourriel(saisie.courriel().valeur());
        ligne.setLangue(saisie.langue().name());
        ligne.setRecueA(demande.reception().recueA());
        ligne.setEcheance(demande.reception().echeance());
        DemandeDAccesAuPortail.Suivi suivi = demande.suivi();
        ligne.setEtat(suivi.etat().name());
        ligne.setExamineeA(suivi.examineeA());
        Optional.ofNullable(suivi.traitement()).ifPresent(traitement -> versLigne(traitement, ligne));
        return ligne;
    }

    private static void versLigne(DemandeDAccesAuPortail.Traitement traitement, DemandeDAccesAuPortailJpa ligne) {
        ligne.setTraiteeA(traitement.traiteeA());
        ligne.setTraiteePar(traitement.traiteePar());
        ligne.setUsagerId(traitement.usager() == null ? null : traitement.usager().valeur());
        ligne.setMotifDeRejet(traitement.motif() == null ? null : traitement.motif().texte());
    }

    private static DemandeDAccesAuPortail versDomaine(DemandeDAccesAuPortailJpa ligne) {
        DemandeDAccesAuPortail.Traitement traitement = ligne.getTraiteeA() == null ? null
                : new DemandeDAccesAuPortail.Traitement(ligne.getTraiteeA(), ligne.getTraiteePar(),
                        ligne.getUsagerId() == null ? null : new IdentifiantUsager(ligne.getUsagerId()),
                        ligne.getMotifDeRejet() == null ? null : new MotifDeRejet(ligne.getMotifDeRejet()));
        return DemandeDAccesAuPortail.reconstituer(ligne.getIdentifiant(),
                new IdentifiantEtablissement(ligne.getEtablissement()),
                new DemandeDAccesAuPortail.Saisie(new IdentiteDeclaree(ligne.getPrenom(), ligne.getNom(),
                        ligne.getDateDeNaissance()), new CourrielDeclare(ligne.getCourriel()),
                        LangueDeLInvitation.valueOf(ligne.getLangue())),
                new DemandeDAccesAuPortail.Reception(ligne.getRecueA(), ligne.getEcheance()),
                new DemandeDAccesAuPortail.Suivi(EtatDeLaDemandeDAcces.valueOf(ligne.getEtat()), ligne.getExamineeA(),
                        traitement));
    }
}
