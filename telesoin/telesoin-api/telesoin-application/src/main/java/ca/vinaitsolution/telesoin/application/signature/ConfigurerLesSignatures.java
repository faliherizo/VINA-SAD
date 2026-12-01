package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaDeclinaison;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDesRegles;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuType;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueRole;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Administrer la matrice des signatures de l'établissement (critère 4.8 du Devis, ADR-0041; addenda 1 Q18 et Q25,
 * ADR-0173) : pour chaque type de document — et, pour une version de plan, pour chaque type de plan —, une suite de
 * versions datées, chacune décrivant le circuit : signature de l'auteur requise ou non, puis N étapes ordonnées,
 * confiées chacune à un rôle ou à une équipe, avec le nombre de signatures qu'elle attend. Publier ajoute une
 * version, au journal; rien ne se modifie ni ne se retire, et une version ne prend jamais effet avant le jour de sa
 * publication.
 */
public class ConfigurerLesSignatures {

    static final String CONFIGURER = "dossier-sante.signatures.configurer";

    private final PortesDesSignatures portes;

    public ConfigurerLesSignatures(PortesDesSignatures portes) {
        this.portes = portes;
    }

    /**
     * Une étape du circuit à publier.
     *
     * @param groupe {@code ROLE} ou {@code EQUIPE}
     * @param code   code du rôle, ou identifiant de l'équipe
     */
    public record NouvelleEtape(Etape nature, String groupe, String code, int signaturesRequises) {
    }

    /**
     * Une version à publier pour un type de document, ou pour une de ses déclinaisons.
     *
     * @param declinaison la déclinaison (type de plan) visée; absente pour la règle générale du type
     * @param etapes      le circuit, dans son ordre; absent, la forme d'avant la matrice s'applique — une cosignature
     *                    par {@code roleCosignataire}, puis une approbation par {@code roleApprobateur}
     */
    public record NouvelleRegle(String type, String declinaison, LocalDate enVigueurLe, boolean signatureRequise,
                                String roleCosignataire, String roleApprobateur, List<NouvelleEtape> etapes,
                                String motif) {

        /** La forme d'avant la matrice : une cosignature et une approbation, pour tout le type. */
        public NouvelleRegle(String type, LocalDate enVigueurLe, boolean signatureRequise, String roleCosignataire,
                             String roleApprobateur, String motif) {
            this(type, null, enVigueurLe, signatureRequise, roleCosignataire, roleApprobateur, null, motif);
        }
    }

    @Journalise(ActeJournalise.CONSULTER_LES_REGLES_DE_SIGNATURE)
    public VueDesRegles regles(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_ADMINISTRATION);
        return vue(contexte);
    }

    @Journalise(ActeJournalise.PUBLIER_UNE_REGLE_DE_SIGNATURE)
    public VueDesRegles publier(ContexteAutorisation contexte, NouvelleRegle nouvelle) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement ici = contexte.etablissement();
        SourceDeDocuments source = portes.sources().source(nouvelle.type());
        Declinaison declinaison = declinaison(source, ici, nouvelle.declinaison());
        ExigencesDeSignature exigences = exigences(nouvelle);
        exigerDesGroupesActifs(contexte, exigences);
        RegleDeSignature publiee = portes.regles().regles(ici, source.type(), declinaison).publier(
                portes.horodatage().nouvelIdentifiant(), nouvelle.enVigueurLe(), exigences,
                new RegleDeSignature.Publication(contexte.identifiantUtilisateur(), portes.horodatage().maintenant(),
                        nouvelle.motif()), portes.aujourdHui(ici));
        portes.regles().publier(publiee);
        return vue(contexte);
    }

    /** La déclinaison visée : la règle générale si aucune n'est nommée; sinon une déclinaison active de la source. */
    private static Declinaison declinaison(SourceDeDocuments source, IdentifiantEtablissement etablissement,
                                           String code) {
        if (code == null || code.isBlank() || Declinaison.GENERALE.code().equals(code)) {
            return Declinaison.GENERALE;
        }
        return source.declinaisons(etablissement).stream()
                .filter(offerte -> offerte.estActive() && offerte.declinaison().code().equals(code))
                .map(SourceDeDocuments.DeclinaisonOfferte::declinaison).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.signature.circuit.declinaison-inconnue",
                        "« {{declinaison}} » n'est pas une déclinaison active de ce type de document.",
                        ParametreDeRefus.texte("declinaison", code)));
    }

    private static ExigencesDeSignature exigences(NouvelleRegle nouvelle) {
        if (nouvelle.etapes() == null) {
            return new ExigencesDeSignature(nouvelle.signatureRequise(), Optional.ofNullable(nouvelle.roleCosignataire()),
                    Optional.ofNullable(nouvelle.roleApprobateur()));
        }
        List<EtapeDuCircuit> etapes = new ArrayList<>();
        for (NouvelleEtape etape : nouvelle.etapes()) {
            etapes.add(new EtapeDuCircuit(etapes.size() + 1, etape.nature(),
                    new GroupeDeSignataires(nature(etape.groupe()), etape.code()), etape.signaturesRequises()));
        }
        return new ExigencesDeSignature(nouvelle.signatureRequise(), etapes);
    }

    private static GroupeDeSignataires.Nature nature(String groupe) {
        return Arrays.stream(GroupeDeSignataires.Nature.values()).filter(nature -> nature.name().equals(groupe))
                .findFirst().orElseThrow(() -> new RegleMetierViolee("refus.application.signature.circuit.nature-de-groupe",
                        "Une étape est confiée à un rôle (ROLE) ou à une équipe (EQUIPE)."));
    }

    /** Chaque groupe nommé est un rôle actif ou une équipe active de l'établissement, maintenant. */
    private void exigerDesGroupesActifs(ContexteAutorisation contexte, ExigencesDeSignature exigences) {
        Set<String> roles = portes.qualites().rolesActifs(contexte.etablissement()).stream()
                .map(Intervenant.Role::code).collect(Collectors.toSet());
        Set<String> equipes = portes.qualites().equipes().actives(contexte).stream()
                .map(Intervenant.Equipe::identifiant).collect(Collectors.toSet());
        for (EtapeDuCircuit etape : exigences.etapes()) {
            GroupeDeSignataires groupe = etape.groupe();
            boolean actif = groupe.nature() == GroupeDeSignataires.Nature.ROLE
                    ? roles.contains(groupe.code()) : equipes.contains(groupe.code());
            if (!actif) {
                throw new RegleMetierViolee("refus.application.signature.circuit.groupe-inactif",
                        "Le groupe « {{groupe}} » de l'étape {{rang}} n'est pas un rôle actif ni une équipe active "
                                + "de l'établissement.",
                        ParametreDeRefus.texte("groupe", groupe.code()), ParametreDeRefus.nombre("rang", etape.rang()));
            }
        }
    }

    private VueDesRegles vue(ContexteAutorisation contexte) {
        IdentifiantEtablissement etablissement = contexte.etablissement();
        List<Intervenant.Equipe> equipes = portes.qualites().equipes().actives(contexte);
        LectureDesSignatures lecture = new LectureDesSignatures(portes.qualites().roles(etablissement), equipes,
                portes.fuseau(etablissement));
        LocalDate aujourdHui = portes.aujourdHui(etablissement);
        List<VueDuType> types = new ArrayList<>();
        for (SourceDeDocuments source : portes.sources().toutes()) {
            ReglesDeSignature regles = portes.regles().regles(etablissement, source.type());
            types.add(new VueDuType(source.type().code(), source.libelle(),
                    regles.enVigueurLe(aujourdHui).map(lecture::regle).orElse(null),
                    regles.versions().stream().map(lecture::regle).toList(),
                    declinaisons(etablissement, source, lecture, aujourdHui)));
        }
        List<VueRole> roles = portes.qualites().rolesActifs(etablissement).stream()
                .map(role -> new VueRole(role.code(), role.libelle())).toList();
        return new VueDesRegles(aujourdHui, types, roles,
                equipes.stream().map(equipe -> new VueRole(equipe.identifiant(), equipe.libelle())).toList());
    }

    private List<VueDeLaDeclinaison> declinaisons(IdentifiantEtablissement etablissement, SourceDeDocuments source,
                                                  LectureDesSignatures lecture, LocalDate aujourdHui) {
        TypeDeDocument type = source.type();
        return source.declinaisons(etablissement).stream().map(offerte -> {
            ReglesDeSignature regles = portes.regles().regles(etablissement, type, offerte.declinaison());
            return new VueDeLaDeclinaison(offerte.declinaison().code(), offerte.libelle(), offerte.estActive(),
                    regles.enVigueurLe(aujourdHui).map(lecture::regle).orElse(null),
                    regles.versions().stream().map(lecture::regle).toList());
        }).toList();
    }
}
