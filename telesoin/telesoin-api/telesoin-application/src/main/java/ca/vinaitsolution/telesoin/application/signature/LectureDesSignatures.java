package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueActe;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VuePublication;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueRegle;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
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
    private final ZoneId fuseau;

    LectureDesSignatures(List<RoleDEtablissement> roles, ZoneId fuseau) {
        this.roles = List.copyOf(roles);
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

    /** Une version publiée, avec sa publication. */
    VueRegle regle(RegleDeSignature regle) {
        RegleDeSignature.Publication publication = regle.publication();
        return regle(regle.version(), regle.exigences(), regle,
                new VuePublication(publication.par(), publication.le(), local(publication.le()), publication.motif()));
    }

    /** La règle figée à la signature d'un document; aucune, si aucune n'était publiée. */
    VueRegle regle(DossierDeSignature.RegleAppliquee regle) {
        return regle.version() == 0 ? null : regle(regle.version(), regle.exigences(), null, null);
    }

    private VueRegle regle(int version, ExigencesDeSignature exigences, RegleDeSignature publiee,
                           VuePublication publication) {
        return new VueRegle(version, publiee == null ? null : publiee.enVigueurLe(), exigences.signatureRequise(),
                role(exigences.roleCosignataire()), role(exigences.roleApprobateur()), publication);
    }

    VueActe acte(ActeDeSignature acte) {
        return new VueActe(acte.etape(), acte.issue(), acte.signataire().identifiant(), acte.signataire().nom(),
                new VueRole(acte.signataire().qualite().code(), acte.signataire().qualite().libelle()),
                acte.signataire().profession().orElse(null), acte.le(), local(acte.le()), acte.motif().orElse(null));
    }
}
