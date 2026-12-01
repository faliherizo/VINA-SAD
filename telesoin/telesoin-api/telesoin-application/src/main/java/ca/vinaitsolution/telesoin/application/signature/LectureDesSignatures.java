package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.EtatDeLEtape;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueActe;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuCircuit;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueEtape;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueEtapeDuCircuit;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueGroupe;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaPreuvePersonnelle;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuSceau;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VuePublication;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueRegle;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Traduit règles et actes en vues, pour une requête : les libellés des rôles et le fuseau de l'établissement
 * sont lus une fois (ADR-0041).
 */
final class LectureDesSignatures {

    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final List<RoleDEtablissement> roles;
    private final List<Intervenant.Equipe> equipes;
    private final ZoneId fuseau;

    LectureDesSignatures(List<RoleDEtablissement> roles, ZoneId fuseau) {
        this(roles, List.of(), fuseau);
    }

    /** Avec les équipes que nomment les circuits lus, pour leurs libellés (ADR-0173). */
    LectureDesSignatures(List<RoleDEtablissement> roles, List<Intervenant.Equipe> equipes, ZoneId fuseau) {
        this.roles = List.copyOf(roles);
        this.equipes = List.copyOf(equipes);
        this.fuseau = fuseau;
    }

    String fuseau() {
        return fuseau.getId();
    }

    String local(Instant instant) {
        return HORODATAGE.format(instant.atZone(fuseau));
    }

    VueRole role(String code) {
        return new VueRole(code, QualitesDesIntervenants.libelle(roles, code));
    }

    private VueRole role(Optional<String> code) {
        return code.map(this::role).orElse(null);
    }

    /** Le groupe d'une étape, son libellé lu parmi les rôles ou les équipes; son code s'il n'y figure plus. */
    VueGroupe groupe(GroupeDeSignataires groupe) {
        String libelle = groupe.nature() == GroupeDeSignataires.Nature.ROLE
                ? QualitesDesIntervenants.libelle(roles, groupe.code())
                : equipes.stream().filter(equipe -> equipe.identifiant().equals(groupe.code())).findFirst()
                        .map(Intervenant.Equipe::libelle).orElse(groupe.code());
        return new VueGroupe(groupe.nature().name(), groupe.code(), libelle);
    }

    /** Le groupe vu comme la file le montre : son code et son libellé. */
    VueRole role(GroupeDeSignataires groupe) {
        VueGroupe vue = groupe(groupe);
        return new VueRole(vue.code(), vue.libelle());
    }

    private List<VueEtape> etapes(ExigencesDeSignature exigences) {
        return exigences.etapes().stream().map(etape -> new VueEtape(etape.rang(), etape.nature(),
                groupe(etape.groupe()), etape.signaturesRequises())).toList();
    }

    /** Le circuit qu'un document parcourra une fois signé : toutes ses étapes à venir. */
    VueDuCircuit circuit(ExigencesDeSignature exigences, boolean remplace) {
        return new VueDuCircuit(exigences.etapes().stream().map(etape -> new VueEtapeDuCircuit(etape.rang(),
                etape.nature(), groupe(etape.groupe()), etape.signaturesRequises(), 0,
                remplace ? EtatDeLEtape.INTERROMPUE : EtatDeLEtape.A_VENIR)).toList(), remplace);
    }

    /** Le circuit d'un document signé : ce que chaque étape a reçu, et où il en est. */
    VueDuCircuit circuit(DossierDeSignature dossier, boolean remplace) {
        Optional<EtapeDuCircuit> ouverte = dossier.etapeEnCours();
        boolean interrompu = remplace || dossier.etat() == EtatDeSignature.REFUSE;
        return new VueDuCircuit(dossier.regle().exigences().etapes().stream().map(etape -> {
            int obtenues = dossier.obtenuesA(etape);
            return new VueEtapeDuCircuit(etape.rang(), etape.nature(), groupe(etape.groupe()),
                    etape.signaturesRequises(), obtenues, etat(etape, obtenues, ouverte, interrompu));
        }).toList(), remplace);
    }

    private static EtatDeLEtape etat(EtapeDuCircuit etape, int obtenues, Optional<EtapeDuCircuit> ouverte,
                                     boolean interrompu) {
        if (obtenues == etape.signaturesRequises()) {
            return EtatDeLEtape.FAITE;
        }
        if (interrompu) {
            return EtatDeLEtape.INTERROMPUE;
        }
        return ouverte.filter(etape::equals).isPresent() ? EtatDeLEtape.OUVERTE : EtatDeLEtape.A_VENIR;
    }

    /** Une version publiée, avec sa publication. */
    VueRegle regle(RegleDeSignature regle) {
        RegleDeSignature.Publication publication = regle.publication();
        return regle(regle.version(), regle.exigences(), regle,
                new VuePublication(publication.par(), publication.le(), local(publication.le()), publication.motif()),
                regle.declinaison().code());
    }

    /** La règle figée à la signature d'un document; aucune, si aucune n'était publiée. */
    VueRegle regle(DossierDeSignature.RegleAppliquee regle) {
        return regle.version() == 0 ? null : regle(regle.version(), regle.exigences(), null, null, null);
    }

    private VueRegle regle(int version, ExigencesDeSignature exigences, RegleDeSignature publiee,
                           VuePublication publication, String declinaison) {
        return new VueRegle(version, publiee == null ? null : publiee.enVigueurLe(), exigences.signatureRequise(),
                role(exigences.roleCosignataire()), role(exigences.roleApprobateur()), publication, declinaison,
                etapes(exigences));
    }

    /** Un sceau et ce que son fournisseur en atteste. */
    record Verifie(SceauElectronique sceau, VerificationDuSceau verification) {
    }

    /** Le sceau d'un acte accordé, vérifié; sans sceau, l'acte est dit tel, jamais valide. */
    VueDuSceau sceau(ActeDeSignature acte, Optional<Verifie> verifie, Optional<PreuveDeSignaturePersonnelle> preuve) {
        if (verifie.isEmpty()) {
            return new VueDuSceau(acte.etape(), acte.signataire().nom(), null, null, null, false, false, null, null,
                    null, null, null);
        }
        SceauElectronique sceau = verifie.get().sceau();
        VerificationDuSceau verification = verifie.get().verification();
        Optional<Instant> horodatage = verification.horodatage();
        return new VueDuSceau(acte.etape(), acte.signataire().nom(), sceau.fournisseur(), sceau.scelleLe(),
                local(sceau.scelleLe()), sceau.horodate(), verification.valide(),
                verification.signataire().orElse(null), horodatage.orElse(null), horodatage.map(this::local).orElse(null),
                verification.niveau().orElse(null), preuve.map(this::personnelle).orElse(null));
    }

    private VueDeLaPreuvePersonnelle personnelle(PreuveDeSignaturePersonnelle preuve) {
        return new VueDeLaPreuvePersonnelle(preuve.fournisseur(), preuve.enveloppe().identifiant(),
                preuve.niveau().code(), preuve.authentification().methodes().stream().sorted().toList(),
                preuve.authentification().authentifieeA(), local(preuve.authentification().authentifieeA()),
                preuve.signeeLe(), local(preuve.signeeLe()));
    }

    /** Un acte du dossier, avec le rang de l'étape du circuit où il a été fait (0 : la signature de l'auteur). */
    VueActe acte(DossierDeSignature dossier, ActeDeSignature acte) {
        return new VueActe(acte.etape(), acte.issue(), acte.signataire().identifiant(), acte.signataire().nom(),
                new VueRole(acte.signataire().qualite().code(), acte.signataire().qualite().libelle()),
                acte.signataire().profession().orElse(null), acte.le(), local(acte.le()), acte.motif().orElse(null),
                dossier.rangDe(acte));
    }
}
