package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dossiers et règles de signature en mémoire (ADR-0041), fidèles aux contrats des ports : ajout seul,
 * signature et décision concurrentes refusées comme le feraient les clés de la base.
 */
public final class SignaturesEnMemoire implements DepotDossiersDeSignature, DepotReglesDeSignature {

    private final Map<String, DossierDeSignature> dossiers = new LinkedHashMap<>();
    private final List<RegleDeSignature> regles = new ArrayList<>();

    private static String cle(IdentifiantEtablissement etablissement, DocumentSignable.Reference reference) {
        return etablissement.code() + "|" + reference.type().code() + "|" + reference.identifiant();
    }

    @Override
    public void ouvrir(DossierDeSignature dossier) {
        String cle = cle(dossier.document().etablissement(), dossier.document().reference());
        if (dossiers.putIfAbsent(cle, dossier) != null) {
            throw new ActeDeSignatureEnConflit("Ce document vient d'être signé.");
        }
    }

    @Override
    public void consigner(DossierDeSignature dossier) {
        String cle = cle(dossier.document().etablissement(), dossier.document().reference());
        DossierDeSignature courant = dossiers.get(cle);
        if (courant == null || courant.actes().size() != dossier.actes().size() - 1) {
            throw new ActeDeSignatureEnConflit("Cette étape vient d'être décidée par une autre personne.");
        }
        dossiers.put(cle, dossier);
    }

    @Override
    public Optional<DossierDeSignature> dossier(IdentifiantEtablissement etablissement,
                                                DocumentSignable.Reference reference) {
        return Optional.ofNullable(dossiers.get(cle(etablissement, reference)));
    }

    @Override
    public List<DossierDeSignature> enAttente(IdentifiantEtablissement etablissement) {
        return dossiers.values().stream().filter(dossier -> dossier.document().etablissement().equals(etablissement))
                .filter(dossier -> dossier.etapeAttendue().isPresent()).toList();
    }

    @Override
    public void publier(RegleDeSignature regle) {
        if (regles.stream().anyMatch(publiee -> publiee.etablissement().equals(regle.etablissement())
                && publiee.type().equals(regle.type()) && publiee.version() == regle.version())) {
            throw new IllegalStateException("Rang déjà publié.");
        }
        regles.add(regle);
    }

    @Override
    public ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type) {
        return ReglesDeSignature.de(etablissement, type, regles.stream()
                .filter(regle -> regle.etablissement().equals(etablissement) && regle.type().equals(type)).toList());
    }
}
