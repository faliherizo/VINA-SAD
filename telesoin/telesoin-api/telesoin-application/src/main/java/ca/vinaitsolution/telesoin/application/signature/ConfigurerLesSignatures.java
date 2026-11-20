package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDesRegles;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuType;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueRole;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Configurer les règles de signature de l'établissement (critère 4.8 du Devis, ADR-0041) : pour chaque type
 * de document, une suite de versions datées — signature requise ou non, rôle qui cosigne, rôle qui
 * approuve. Publier ajoute une version; rien ne se modifie ni ne se retire, et une version ne prend jamais
 * effet avant le jour de sa publication.
 */
public class ConfigurerLesSignatures {

    static final String CONFIGURER = "dossier-sante.signatures.configurer";

    private final PortesDesSignatures portes;

    public ConfigurerLesSignatures(PortesDesSignatures portes) {
        this.portes = portes;
    }

    /** Une version à publier pour un type de document. */
    public record NouvelleRegle(String type, LocalDate enVigueurLe, boolean signatureRequise,
                                String roleCosignataire, String roleApprobateur, String motif) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_REGLES_DE_SIGNATURE)
    public VueDesRegles regles(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_ADMINISTRATION);
        return vue(contexte.etablissement());
    }

    @Journalise(ActeJournalise.PUBLIER_UNE_REGLE_DE_SIGNATURE)
    public VueDesRegles publier(ContexteAutorisation contexte, NouvelleRegle nouvelle) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement ici = contexte.etablissement();
        SourceDeDocuments source = portes.sources().source(nouvelle.type());
        ExigencesDeSignature exigences = new ExigencesDeSignature(nouvelle.signatureRequise(),
                Optional.ofNullable(nouvelle.roleCosignataire()), Optional.ofNullable(nouvelle.roleApprobateur()));
        exigerDesRolesActifs(ici, exigences);
        RegleDeSignature publiee = portes.regles().regles(ici, source.type()).publier(
                portes.horodatage().nouvelIdentifiant(), nouvelle.enVigueurLe(), exigences,
                new RegleDeSignature.Publication(contexte.identifiantUtilisateur(), portes.horodatage().maintenant(),
                        nouvelle.motif()), portes.aujourdHui(ici));
        portes.regles().publier(publiee);
        return vue(ici);
    }

    private void exigerDesRolesActifs(IdentifiantEtablissement etablissement, ExigencesDeSignature exigences) {
        List<String> actifs = portes.qualites().rolesActifs(etablissement).stream().map(Intervenant.Role::code).toList();
        for (Optional<String> exige : List.of(exigences.roleCosignataire(), exigences.roleApprobateur())) {
            if (exige.isPresent() && !actifs.contains(exige.get())) {
                throw new RegleMetierViolee("Le rôle « %s » n'est pas un rôle actif de l'établissement."
                        .formatted(exige.get()));
            }
        }
    }

    private VueDesRegles vue(IdentifiantEtablissement etablissement) {
        LectureDesSignatures lecture = new LectureDesSignatures(portes.qualites().roles(etablissement),
                portes.fuseau(etablissement));
        LocalDate aujourdHui = portes.aujourdHui(etablissement);
        List<VueDuType> types = new ArrayList<>();
        for (SourceDeDocuments source : portes.sources().toutes()) {
            ReglesDeSignature regles = portes.regles().regles(etablissement, source.type());
            types.add(new VueDuType(source.type().code(), source.libelle(),
                    regles.enVigueurLe(aujourdHui).map(lecture::regle).orElse(null),
                    regles.versions().stream().map(lecture::regle).toList()));
        }
        List<VueRole> roles = portes.qualites().rolesActifs(etablissement).stream()
                .map(role -> new VueRole(role.code(), role.libelle())).toList();
        return new VueDesRegles(aujourdHui, types, roles);
    }
}
