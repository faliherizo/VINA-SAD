package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Signatures personnelles, preuves et événements reçus, en mémoire (ADR-0126). */
public final class SignaturesPersonnellesEnMemoire implements DepotSignaturesPersonnelles, DepotEvenementsDeSignature {

    private record Conservee(IdentifiantEtablissement etablissement, UUID dossier, PreuveDeSignaturePersonnelle preuve) {
    }

    private final Map<String, SignaturePersonnelleEnCours> signatures = new LinkedHashMap<>();
    private final Map<UUID, Conservee> preuves = new LinkedHashMap<>();
    public final List<EvenementDeSignatureRecu> evenements = new ArrayList<>();

    @Override
    public void ouvrir(SignaturePersonnelleEnCours signature) {
        if (signatures.putIfAbsent(signature.enveloppe().identifiant(), signature) != null) {
            throw new IllegalStateException("Enveloppe déjà ouverte.");
        }
    }

    @Override
    public void changer(SignaturePersonnelleEnCours signature) {
        signatures.replace(signature.enveloppe().identifiant(), signature);
    }

    @Override
    public Optional<SignaturePersonnelleEnCours> signature(IdentifiantEtablissement etablissement,
                                                           EnveloppeDeSignature enveloppe) {
        return parEnveloppe(enveloppe).filter(trouvee -> trouvee.etablissement().equals(etablissement));
    }

    @Override
    public Optional<SignaturePersonnelleEnCours> parEnveloppe(EnveloppeDeSignature enveloppe) {
        return Optional.ofNullable(signatures.get(enveloppe.identifiant()));
    }

    @Override
    public Optional<SignaturePersonnelleEnCours> derniere(IdentifiantEtablissement etablissement,
                                                          DocumentSignable.Reference reference, String intervenant) {
        return signatures.values().stream().filter(une -> une.etablissement().equals(etablissement)
                        && une.demande().reference().equals(reference) && une.demande().intervenant().equals(intervenant))
                .max(Comparator.comparing(SignaturePersonnelleEnCours::ouverteLe));
    }

    @Override
    public void conserver(DossierDeSignature dossier, PreuveDeSignaturePersonnelle preuve) {
        if (preuves.putIfAbsent(dossier.dernierActe().identifiant(), new Conservee(dossier.document().etablissement(),
                dossier.document().identifiant(), preuve)) != null) {
            throw new IllegalStateException("Cet acte a déjà sa preuve.");
        }
    }

    @Override
    public Map<UUID, PreuveDeSignaturePersonnelle> preuves(IdentifiantEtablissement etablissement, UUID dossier) {
        Map<UUID, PreuveDeSignaturePersonnelle> du = new LinkedHashMap<>();
        preuves.forEach((acte, conservee) -> {
            if (conservee.etablissement().equals(etablissement) && conservee.dossier().equals(dossier)) {
                du.put(acte, conservee.preuve());
            }
        });
        return du;
    }

    @Override
    public boolean consigner(EvenementDeSignatureRecu evenement, Optional<IdentifiantEtablissement> etablissement) {
        if (evenements.stream().anyMatch(recu -> recu.fournisseur().equals(evenement.fournisseur())
                && recu.identifiant().equals(evenement.identifiant()))) {
            return false;
        }
        evenements.add(evenement);
        return true;
    }

    public int nombreDePreuves() {
        return preuves.size();
    }
}
