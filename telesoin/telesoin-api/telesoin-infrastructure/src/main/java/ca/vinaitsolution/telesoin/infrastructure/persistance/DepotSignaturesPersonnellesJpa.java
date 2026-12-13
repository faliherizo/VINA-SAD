package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les signatures personnelles et leurs preuves (Liquibase 167, ADR-0126; ADR-0229). Une signature en cours change
 * d'état jusqu'à sa clôture; une preuve s'ajoute, et la base refuse de la modifier ou de l'effacer hors d'une
 * destruction sur instruction.
 */
@Repository
public class DepotSignaturesPersonnellesJpa implements DepotSignaturesPersonnelles {

    private final SignaturesPersonnellesRepository signatures;
    private final PreuvesDeSignaturePersonnelleRepository preuves;

    public DepotSignaturesPersonnellesJpa(SignaturesPersonnellesRepository signatures,
                                          PreuvesDeSignaturePersonnelleRepository preuves) {
        this.signatures = signatures;
        this.preuves = preuves;
    }

    @Override
    @Transactional
    public void ouvrir(SignaturePersonnelleEnCours signature) {
        signatures.save(SignaturePersonnelleJpa.de(signature));
    }

    /** Une signature que le dépôt ne connaît pas dans cet établissement reste inconnue : rien ne change. */
    @Override
    @Transactional
    public void changer(SignaturePersonnelleEnCours signature) {
        signatures.findByEnveloppeAndEtablissement(signature.enveloppe().identifiant(), signature.etablissement().code())
                .ifPresent(enBase -> enBase.changer(signature));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SignaturePersonnelleEnCours> signature(IdentifiantEtablissement etablissement,
                                                           EnveloppeDeSignature enveloppe) {
        return signatures.findByEnveloppeAndEtablissement(enveloppe.identifiant(), etablissement.code())
                .map(SignaturePersonnelleJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SignaturePersonnelleEnCours> parEnveloppe(EnveloppeDeSignature enveloppe) {
        return signatures.findById(enveloppe.identifiant()).map(SignaturePersonnelleJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SignaturePersonnelleEnCours> derniere(IdentifiantEtablissement etablissement,
                                                          DocumentSignable.Reference reference, String intervenant) {
        return signatures.findFirstByEtablissementAndTypeDocumentAndDocumentAndIntervenantOrderByOuverteLeDescEnveloppeAsc(
                etablissement.code(), reference.type().code(), reference.identifiant(), intervenant)
                .map(SignaturePersonnelleJpa::versDomaine);
    }

    @Override
    @Transactional
    public void conserver(DossierDeSignature dossier, PreuveDeSignaturePersonnelle preuve) {
        preuves.save(PreuveDeSignaturePersonnelleJpa.de(dossier, preuve));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, PreuveDeSignaturePersonnelle> preuves(IdentifiantEtablissement etablissement, UUID dossier) {
        return preuves.duDossier(etablissement.code(), dossier).stream().collect(Collectors.toUnmodifiableMap(
                PreuveDeSignaturePersonnelleJpa::getId, PreuveDeSignaturePersonnelleJpa::versDomaine));
    }
}
