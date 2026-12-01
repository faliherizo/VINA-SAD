package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueATraiter;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * La file « à cosigner / à approuver » de la personne connectée (critère 4.8 du Devis, ADR-0041) : les
 * documents signés dont l'étape ouverte du circuit lui revient — elle n'en est pas l'auteur, n'y a pas déjà signé,
 * fait partie du groupe de l'étape (rôle ou équipe, ADR-0173) et tient la permission de l'étape — et dont l'usager
 * relève de sa portée d'équipe (FONC-T01). Une version remplacée par une plus récente n'y figure plus. Les plus
 * anciennes signatures d'abord : ce sont elles qui attendent depuis le plus longtemps.
 */
public class FileDesSignatures {

    private final PortesDesSignatures portes;

    public FileDesSignatures(PortesDesSignatures portes) {
        this.portes = portes;
    }

    @Journalise(ActeJournalise.CONSULTER_LA_FILE_DES_SIGNATURES)
    public List<VueATraiter> aTraiter(ContexteAutorisation contexte) {
        contexte.exigerPermission(SignerLesDocuments.CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        Intervenant moi = portes.qualites().de(contexte);
        LectureDesSignatures lecture = new LectureDesSignatures(portes.qualites().roles(contexte.etablissement()),
                moi.equipes(), portes.fuseau(contexte.etablissement()));
        List<VueATraiter> file = new ArrayList<>();
        for (DossierDeSignature dossier : portes.dossiers().enAttente(contexte.etablissement())) {
            Optional<Etape> etape = dossier.etapeOuverteA(moi);
            if (etape.isPresent() && peutDecider(contexte, dossier, etape.get()) && !estRemplace(contexte, dossier)) {
                file.add(vue(contexte, dossier, etape.get(), lecture));
            }
        }
        file.sort(Comparator.comparing(VueATraiter::signeLe));
        return List.copyOf(file);
    }

    private boolean peutDecider(ContexteAutorisation contexte, DossierDeSignature dossier, Etape etape) {
        String permission = etape == Etape.APPROBATION ? SignerLesDocuments.APPROUVER : SignerLesDocuments.COSIGNER;
        if (!contexte.possedePermission(permission, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE)) {
            return false;
        }
        try {
            portes.portee().exiger(contexte, permission, dossier.document().usager());
            return true;
        } catch (AccesRefuse horsDePortee) {
            return false;
        }
    }

    /** Une version remplacée par une plus récente n'attend plus personne : son circuit est interrompu (ADR-0173). */
    private boolean estRemplace(ContexteAutorisation contexte, DossierDeSignature dossier) {
        DocumentSignable.Reference reference = dossier.document().reference();
        return portes.sources().source(reference.type())
                .document(contexte, dossier.document().usager(), reference.identifiant())
                .map(DocumentSignable::estRemplace).orElse(false);
    }

    private VueATraiter vue(ContexteAutorisation contexte, DossierDeSignature dossier, Etape etape,
                            LectureDesSignatures lecture) {
        DossierDeSignature.Signe document = dossier.document();
        ActeDeSignature signature = dossier.actes().get(0);
        String nomDeLUsager = portes.usagers().parIdentifiant(contexte, document.usager())
                .map(Usager::nomAffichage).orElse("");
        return new VueATraiter(document.usager().valeur(), nomDeLUsager, document.reference().type().code(),
                portes.sources().source(document.reference().type()).libelle(), document.reference().identifiant(),
                document.titre(), signature.signataire().nom(), signature.le(), lecture.local(signature.le()), etape,
                lecture.role(dossier.groupeAttendu().orElseThrow()), dossier.etapeEnCours().orElseThrow().rang());
    }
}
