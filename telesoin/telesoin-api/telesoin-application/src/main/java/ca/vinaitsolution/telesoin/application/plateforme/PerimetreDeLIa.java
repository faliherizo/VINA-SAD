package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AssujettissementALAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.SituationDeLIa;
import ca.vinaitsolution.telesoin.domain.plateforme.SystemeDIa;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Ce qui, dans la plateforme déployée, relève de l'intelligence artificielle ou pourrait passer pour
 * tel : les systèmes, les moteurs offerts pour chacun, celui que chaque établissement a retenu, et la
 * fiche de chaque système (Contrat 10.26.04 c; Devis 21.1, 21.2, 21.4).
 *
 * <p>La fiche est assemblée au démarrage à partir des libellés traduits; une rubrique manquante empêche
 * le démarrage, comme pour les modules (RG-103-6) : un inventaire incomplet ne se découvre pas le jour où
 * l'organisme le demande. Le moteur, lui, se lit à chaque consultation : il dépend de l'établissement.
 *
 * <p>Nom, finalité, sources et fiche se lisent aussi dans la langue de l'écran (critère 1.2, ADR-0122) : une fiche
 * n'est servie dans une autre langue que si toutes ses rubriques y sont rédigées, sinon elle reste entière en
 * français — jamais un mélange — et la vue dit sa langue.
 */
public class PerimetreDeLIa {

    /**
     * Un système déclaré par la plateforme.
     *
     * @param cle     clé stable; finalité, sources et rubriques de la fiche se lisent dans les libellés traduits
     * @param module  module dont relève le système
     * @param moteurs les moteurs offerts, et le choix de chaque établissement
     */
    public record DeclarationDeSysteme(String cle, CleDeModule module, MoteursDIa<?> moteurs) {
    }

    /** Un moteur tel que l'organisme le lit : qui, où, et ce qu'il est (21.2, 21.4, 20.3). */
    public record VueMoteurIa(String cle, String signature, String fournisseur, String pays, String region,
                              boolean fondeSurUnModele, boolean transmetHorsDuParc) {

        static VueMoteurIa de(MoteurDIa moteur) {
            return new VueMoteurIa(moteur.cle(), moteur.signature(), moteur.fournisseur(), moteur.lieu().pays(),
                    moteur.lieu().region(), moteur.fondeSurUnModele(), moteur.transmetHorsDuParc());
        }
    }

    /** Un choix de l'établissement, daté et signé. */
    public record VueChoixDeMoteurIa(String moteur, LocalDate effectifDu, String motif, String saisiPar,
                                     Instant saisiA) {

        static VueChoixDeMoteurIa de(ChoixDeMoteurIa choix) {
            return new VueChoixDeMoteurIa(choix.moteur(), choix.effectifDu(), choix.motif(), choix.saisie().auteur(),
                    choix.saisie().a());
        }
    }

    /**
     * Les rubriques de la fiche au-delà de la finalité et des données (Devis 21.2, 21.7, 21.8).
     *
     * @param decisions   processus ou décisions que le système peut influencer
     * @param supervision supervision humaine maintenue
     * @param evaluation  évaluations réalisées et à produire
     */
    public record VueFicheIa(String resultats, String limites, String decisions, String supervision,
                             String evaluation) {
    }

    /**
     * Les moteurs du système pour l'établissement.
     *
     * @param retenu         celui qui sert aujourd'hui
     * @param offreUnChoix   la plateforme en offre plus d'un
     * @param choix          les choix de l'établissement, du plus récent au plus ancien
     * @param empechement    pourquoi le moteur retenu ne peut pas servir aujourd'hui; {@code null} s'il le peut
     * @param choixNonOffert moteur choisi que la plateforme n'offre plus; {@code null} sinon
     */
    public record VueMoteursDuSysteme(VueMoteurIa retenu, List<VueMoteurIa> offerts, boolean offreUnChoix,
                                      List<VueChoixDeMoteurIa> choix, String empechement, String choixNonOffert) {
    }

    /**
     * Un système décrit pour l'organisme.
     *
     * @param moteur               signature du moteur retenu par l'établissement
     * @param soumisALAutorisation il ne sert pas sans autorisation en vigueur
     * @param assujettissement     pourquoi : son module, son moteur (un modèle), ou rien — des règles
     *                             déterministes, qui ne sont pas un système d'IA au sens de 10.26
     *                             (ADR-0020); le registre le dit plutôt que de le taire
     * @param langue               langue du nom, de la finalité, des sources et de la fiche (ADR-0122)
     */
    public record VueSystemeDIa(String cle, String nom, String module, String finalite, String sources, String moteur,
                                boolean transmetHorsDuParc, boolean soumisALAutorisation, String assujettissement,
                                VueFicheIa fiche, VueMoteursDuSysteme moteurs, String langue) {
    }

    private record Textes(String nom, String finalite, String sources, VueFicheIa fiche, LangueDeLibelle langue) {

        static Textes de(List<String> lus, LangueDeLibelle langue) {
            return new Textes(lus.get(0), lus.get(1), lus.get(2),
                    new VueFicheIa(lus.get(3), lus.get(4), lus.get(5), lus.get(6), lus.get(7)), langue);
        }
    }

    private final CatalogueDesModules catalogue;
    private final List<DeclarationDeSysteme> declarations;
    private final TraductionDesLibelles traduction;
    private final Map<String, List<String>> cles = new LinkedHashMap<>();
    private final Map<String, Textes> textes = new LinkedHashMap<>();

    public PerimetreDeLIa(CatalogueDesModules catalogue, List<DeclarationDeSysteme> declarations,
                          TraductionDesLibelles traduction) {
        this.catalogue = catalogue;
        this.declarations = List.copyOf(declarations);
        this.traduction = traduction;
        for (DeclarationDeSysteme declaration : this.declarations) {
            SystemeDIa systeme = systeme(declaration, declaration.moteurs().offerts().getFirst());
            List<String> clesDuSysteme = new ArrayList<>(
                    List.of(systeme.cleNom(), systeme.cleFinalite(), systeme.cleSources()));
            clesDuSysteme.addAll(systeme.clesDeLaFiche());
            cles.put(systeme.cle(), List.copyOf(clesDuSysteme));
            textes.put(systeme.cle(), Textes.de(clesDuSysteme.stream()
                    .map(cle -> traduire(traduction, systeme.cle(), cle)).toList(), LangueDeLibelle.FRANCAIS));
        }
    }

    /** Les systèmes, tels qu'ils servent cet établissement aujourd'hui, décrits en français. */
    public List<VueSystemeDIa> usagesPour(IdentifiantEtablissement etablissement) {
        return usagesPour(etablissement, LangueDeLibelle.FRANCAIS);
    }

    /** Les mêmes, décrits dans la langue demandée quand chaque fiche y est rédigée, en français sinon. */
    public List<VueSystemeDIa> usagesPour(IdentifiantEtablissement etablissement, LangueDeLibelle langue) {
        return declarations.stream().map(declaration -> vue(declaration, etablissement, langue)).toList();
    }

    /** Les moteurs offerts pour un système déclaré. */
    public Optional<MoteursDIa<?>> moteursDu(String systeme) {
        return declarations.stream().filter(declaration -> declaration.cle().equals(systeme)).findFirst()
                .map(DeclarationDeSysteme::moteurs);
    }

    public SituationDeLIa situation(ModulesDuTenant modules, LocalDate jour) {
        return modules.situationDeLIaLe(jour, catalogue);
    }

    private VueSystemeDIa vue(DeclarationDeSysteme declaration, IdentifiantEtablissement etablissement,
                              LangueDeLibelle langue) {
        MoteursDIa<?> moteurs = declaration.moteurs();
        MoteurDIa retenu = moteurs.retenuPour(etablissement);
        SystemeDIa systeme = systeme(declaration, retenu);
        Textes texte = textesEn(systeme.cle(), langue);
        VueMoteursDuSysteme vueMoteurs = new VueMoteursDuSysteme(VueMoteurIa.de(retenu),
                moteurs.offerts().stream().map(VueMoteurIa::de).toList(), moteurs.offreUnChoix(),
                moteurs.historiquePour(etablissement).stream().map(VueChoixDeMoteurIa::de).toList(),
                moteurs.empechementPour(etablissement).orElse(null),
                moteurs.choixNonOffertPour(etablissement).orElse(null));
        return new VueSystemeDIa(systeme.cle(), texte.nom(), systeme.module().valeur(), texte.finalite(),
                texte.sources(), systeme.moteur(), systeme.transmetHorsDuParc(),
                systeme.estSoumisALAutorisation(moduleSoumis(declaration)), systeme.assujettissement().name(),
                texte.fiche(), vueMoteurs, texte.langue().code());
    }

    /** La fiche entière dans cette langue si chacune de ses rubriques y est rédigée, sinon entière en français. */
    private Textes textesEn(String systeme, LangueDeLibelle langue) {
        Textes francais = textes.get(systeme);
        if (LangueDeLibelle.FRANCAIS.equals(langue)) {
            return francais;
        }
        List<Optional<String>> lus = cles.get(systeme).stream().map(cle -> traduction.traduire(cle, langue)).toList();
        return lus.stream().allMatch(Optional::isPresent)
                ? Textes.de(lus.stream().map(Optional::orElseThrow).toList(), langue)
                : francais;
    }

    private SystemeDIa systeme(DeclarationDeSysteme declaration, MoteurDIa moteur) {
        return new SystemeDIa(declaration.cle(), declaration.module(), moteur.signature(), moteur.transmetHorsDuParc(),
                AssujettissementALAutorisationIa.de(moteur.fondeSurUnModele(), moduleSoumis(declaration)));
    }

    private boolean moduleSoumis(DeclarationDeSysteme declaration) {
        return catalogue.exigeUneAutorisationIa(declaration.module());
    }

    private static String traduire(TraductionDesLibelles traduction, String systeme, String cle) {
        return traduction.traduire(cle).orElseThrow(() -> new LibelleManquant(systeme, cle));
    }
}
