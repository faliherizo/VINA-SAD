package ca.vinaitsolution.telesoin.application.facturation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.EssaiDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.FichierDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.LectureDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.LigneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.MiseEnVigueurDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.RegistreDesFormats;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les formats d'import des factures (critère 9.1, ADR-0110) : l'établissement décrit un format, l'essaie à blanc sur un
 * fichier, puis le met en vigueur pour un prestataire ou pour tous — sans développement. Une version ne se modifie pas;
 * l'historique est en ajout seul.
 */
public class GererLesFormatsDeFacture {

    static final String ADMINISTRER = "facturation.formats.administrer";
    static final int APERCU = 20;

    private final Registres registres;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** Les formats, le répertoire des partenaires et les services connus. */
    public record Registres(DepotFormatsDeFacture formats, DepotPartenaires partenaires, ServicesConnus services) {
    }

    public GererLesFormatsDeFacture(Registres registres, Clock horloge, Supplier<UUID> identifiants) {
        this.registres = registres;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Une version à inscrire : pour un prestataire, ou pour tous s'il est absent. */
    public record CommandeFormat(UUID prestataire, String nom, SaisieDeFormat description) {
    }

    /** Un fichier à lire à blanc, comme s'il venait de ce prestataire. */
    public record CommandeEssai(UUID prestataire, byte[] fichier) {
    }

    public record VueVersion(String identifiant, String prestataire, int numero, String nom, SaisieDeFormat description,
                             String creePar, Instant creeLe, boolean essayee, boolean enVigueur) {
    }

    /** Un changement du format en vigueur; {@code nom} et {@code numero} absents : retour au format hérité. */
    public record VueChangement(String prestataire, String nom, Integer numero, String motif, String par, Instant le) {
    }

    /** Le format livré, les versions et les changements, du plus récent au plus ancien. */
    public record VueFormats(SaisieDeFormat livre, List<VueVersion> versions, List<VueChangement> historique) {
    }

    public record VueLigneEssayee(int numero, String nam, String jour, String service, String quantite,
                                  long montantEnCents) {
    }

    /** Ce qu'un essai a lu : rien n'en est enregistré, hors l'empreinte du fichier et les comptes. */
    public record VueEssai(boolean reussi, int lignesLues, long montantEnCents, List<VueLigneEssayee> apercu,
                           List<String> servicesInconnus, List<String> erreurs) {
    }

    public VueFormats formats(ContexteAutorisation contexte) {
        exiger(contexte);
        RegistreDesFormats registre = registres.formats().registre(contexte);
        return new VueFormats(SaisieDeFormat.de(DescriptionDeFormat.tfp1()),
                registre.versions().reversed().stream().map(version -> vue(registre, version)).toList(),
                registre.misesEnVigueur().reversed().stream().map(mise -> vue(registre, mise)).toList());
    }

    @Journalise(ActeJournalise.DECRIRE_UN_FORMAT_DE_FACTURE)
    public VueVersion enregistrer(ContexteAutorisation contexte, CommandeFormat commande) {
        exiger(contexte);
        if (commande.description() == null) {
            throw new RegleMetierViolee("refus.application.facturation.decrivez-format", "Décrivez le format.");
        }
        Optional<UUID> prestataire = Optional.ofNullable(commande.prestataire());
        prestataire.ifPresent(qui -> exigerPartenaire(contexte, qui));
        DescriptionDeFormat description = commande.description().description();
        Set.copyOf(description.codes().prestataires().values()).forEach(qui -> exigerPartenaire(contexte, qui));
        RegistreDesFormats registre = registres.formats().registre(contexte);
        FormatDeFacture version = new FormatDeFacture(identifiants.get(), contexte.etablissement(), prestataire,
                registre.prochainNumero(prestataire), commande.nom(), description, contexte.identifiantUtilisateur(),
                horloge.instant());
        registres.formats().enregistrer(version);
        return vue(registre, version);
    }

    @Journalise(ActeJournalise.ESSAYER_UN_FORMAT_DE_FACTURE)
    public VueEssai essayer(ContexteAutorisation contexte, UUID identifiant, CommandeEssai commande) {
        exiger(contexte);
        FormatDeFacture version = registres.formats().registre(contexte).version(identifiant);
        UUID prestataire = version.prestataire().orElse(commande.prestataire());
        if (prestataire == null) {
            throw new RegleMetierViolee("refus.application.facturation.indiquez-prestataire-dont-vient-fichier",
                    "Indiquez le prestataire dont vient le fichier.");
        }
        exigerPartenaire(contexte, prestataire);
        FichierDeFacture fichier = new FichierDeFacture(prestataire, commande.fichier());
        LectureDeFacture.Lecture lecture = LectureDeFacture.lire(version.description(), fichier);
        EssaiDeFormat essai = new EssaiDeFormat(identifiants.get(), identifiant, fichier.empreinte(),
                lecture.lues().size(), lecture.erreurs().size(), contexte.identifiantUtilisateur(), horloge.instant());
        registres.formats().consigner(contexte.etablissement(), essai);
        return vue(essai, lecture, registres.services().codes(contexte));
    }

    @Journalise(ActeJournalise.CHANGER_LE_FORMAT_DES_FACTURES)
    public VueFormats activer(ContexteAutorisation contexte, UUID identifiant, String motif) {
        exiger(contexte);
        registres.formats().consigner(contexte.etablissement(), registres.formats().registre(contexte)
                .activer(identifiant, geste(contexte, motif)));
        return formats(contexte);
    }

    /** Le retour au format hérité : celui de l'établissement pour un prestataire, le livré pour l'établissement. */
    @Journalise(ActeJournalise.CHANGER_LE_FORMAT_DES_FACTURES)
    public VueFormats retablir(ContexteAutorisation contexte, UUID prestataire, String motif) {
        exiger(contexte);
        registres.formats().consigner(contexte.etablissement(), registres.formats().registre(contexte)
                .retablir(Optional.ofNullable(prestataire), geste(contexte, motif)));
        return formats(contexte);
    }

    private static void exiger(ContexteAutorisation contexte) {
        contexte.exigerPermission(ADMINISTRER, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
    }

    private void exigerPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        registres.partenaires().partenaire(contexte, partenaire)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.facturation.partenaire-introuvable",
                        "Partenaire introuvable."));
    }

    private RegistreDesFormats.Geste geste(ContexteAutorisation contexte, String motif) {
        return new RegistreDesFormats.Geste(identifiants.get(), motif, contexte.identifiantUtilisateur(),
                horloge.instant());
    }

    private static VueVersion vue(RegistreDesFormats registre, FormatDeFacture version) {
        return new VueVersion(version.identifiant().toString(), version.prestataire().map(UUID::toString).orElse(null),
                version.numero(), version.nom(), SaisieDeFormat.de(version.description()), version.creePar(),
                version.creeLe(), registre.estEssayee(version), registre.estEnVigueur(version));
    }

    private static VueChangement vue(RegistreDesFormats registre, MiseEnVigueurDeFormat mise) {
        Optional<FormatDeFacture> version = mise.format().map(registre::version);
        return new VueChangement(mise.prestataire().map(UUID::toString).orElse(null),
                version.map(FormatDeFacture::nom).orElse(null), version.map(FormatDeFacture::numero).orElse(null),
                mise.motif(), mise.par(), mise.le());
    }

    private static VueEssai vue(EssaiDeFormat essai, LectureDeFacture.Lecture lecture, Set<String> connus) {
        return new VueEssai(essai.reussi(), essai.lignesLues(),
                lecture.lignes().stream().mapToLong(LigneDeFacture::montantEnCents).sum(),
                lecture.lues().stream().limit(APERCU).map(lue -> new VueLigneEssayee(lue.numero(), lue.ligne().nam(),
                        lue.ligne().jour().toString(), lue.ligne().codeDeService(),
                        lue.ligne().quantite().toPlainString(), lue.ligne().montantEnCents())).toList(),
                lecture.lignes().stream().map(LigneDeFacture::codeDeService).distinct()
                        .filter(code -> !connus.contains(code)).limit(APERCU).toList(),
                lecture.erreurs().stream().limit(APERCU).toList());
    }
}
