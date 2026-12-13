package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.Issue;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Documents signés, leur circuit figé et leurs actes de signature (Liquibase 087 et 212, ADR-0041, ADR-0173;
 * ADR-0229), en ajout seul. Les index uniques de la base tranchent les courses : une seconde signature du même
 * document, ou deux décisions concurrentes au même ordre du dossier, lèvent {@link ActeDeSignatureEnConflit}.
 */
@Repository
public class DepotDossiersDeSignatureJpa implements DepotDossiersDeSignature {

    private final DocumentsSignesRepository documents;
    private final EtapesDesDocumentsSignesRepository etapes;
    private final ActesDeSignatureRepository actes;

    public DepotDossiersDeSignatureJpa(DocumentsSignesRepository documents, EtapesDesDocumentsSignesRepository etapes,
                                       ActesDeSignatureRepository actes) {
        this.documents = documents;
        this.etapes = etapes;
        this.actes = actes;
    }

    @Override
    @Transactional
    public void ouvrir(DossierDeSignature dossier) {
        try {
            documents.saveAndFlush(DocumentSigneJpa.de(dossier));
        } catch (DataIntegrityViolationException refus) {
            throw enConflitSiUnicite(refus, "Ce document vient d'être signé : relisez-le.");
        }
        etapes.saveAll(dossier.regle().exigences().etapes().stream()
                .map(etape -> EtapeDeDocumentSigneJpa.de(dossier.document(), etape)).toList());
        consigner(dossier);
    }

    @Override
    @Transactional
    public void consigner(DossierDeSignature dossier) {
        try {
            actes.saveAndFlush(ActeDeSignatureJpa.dernierDe(dossier));
        } catch (DataIntegrityViolationException refus) {
            throw enConflitSiUnicite(refus, "Cette étape vient d'être décidée par une autre personne : relisez "
                    + "le document.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DossierDeSignature> dossier(IdentifiantEtablissement etablissement,
                                                DocumentSignable.Reference reference) {
        return documents.findByEtablissementAndTypeDocumentAndDocument(etablissement.code(), reference.type().code(),
                reference.identifiant()).flatMap(document -> reconstituer(List.of(document)).stream().findFirst());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DossierDeSignature> enAttente(IdentifiantEtablissement etablissement) {
        return reconstituer(documents.enAttente(etablissement.code(), Issue.REFUSEE));
    }

    /* Les dossiers de ces documents, avec leur circuit et leurs actes lus en deux requêtes pour tous. */
    private List<DossierDeSignature> reconstituer(List<DocumentSigneJpa> lus) {
        List<UUID> identifiants = ClauseInJamaisVide.ouAucune(lus.stream().map(DocumentSigneJpa::getId).toList());
        Map<UUID, List<EtapeDuCircuit>> circuits = etapes.findByPorteurInOrderByPorteurAscRangAsc(identifiants)
                .stream().collect(Collectors.groupingBy(EtapeDuCircuitEnBase::porteur,
                        Collectors.mapping(EtapeDuCircuitEnBase::versDomaine, Collectors.toList())));
        Map<UUID, List<ActeDeSignature>> actesLus = actes.findByDocumentSigneIn(identifiants).stream()
                .sorted(ActeDeSignatureJpa.DANS_LE_DOSSIER)
                .collect(Collectors.groupingBy(ActeDeSignatureJpa::document,
                        Collectors.mapping(ActeDeSignatureJpa::versDomaine, Collectors.toList())));
        return lus.stream().map(document -> DossierDeSignature.reconstituer(document.signe(),
                document.regle(circuits.getOrDefault(document.getId(), List.of())),
                actesLus.getOrDefault(document.getId(), List.of()))).toList();
    }

    private static RuntimeException enConflitSiUnicite(DataIntegrityViolationException refus, String message) {
        return ViolationDUnicite.est(refus) ? new ActeDeSignatureEnConflit(message) : refus;
    }
}
