package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRetraitsDeVersions;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Doubles en mémoire du lot A3 (ADR-0032) : saisies progressives, retraits de versions, profils. */
public final class FormulairesEnrichisEnMemoire {

    private FormulairesEnrichisEnMemoire() {
    }

    public static final class Saisies implements DepotSaisiesEnCours {

        public final Map<UUID, SaisieEnCours> contenu = new LinkedHashMap<>();
        public final List<ReponseQuestionnaire> fiches = new ArrayList<>();

        /** Copiée à l'écriture : une saisie modifiée sans écriture ne doit pas paraître enregistrée. */
        private static SaisieEnCours copie(SaisieEnCours saisie) {
            return SaisieEnCours.reconstituer(new SaisieEnCours.Etat(saisie.identifiant(), saisie.etablissement(),
                    saisie.usager(), saisie.codeFormulaire(), saisie.numeroVersion(), saisie.auteur(),
                    saisie.contexte().orElse(null), saisie.ouverteA(), saisie.modifieeA(), saisie.reponses(),
                    saisie.origines(), saisie.statut(), saisie.fiche().orElse(null), saisie.closeA().orElse(null)));
        }

        @Override
        public void enregistrer(SaisieEnCours saisie) {
            contenu.put(saisie.identifiant(), copie(saisie));
        }

        @Override
        public void finaliser(SaisieEnCours saisie, ReponseQuestionnaire fiche) {
            fiches.add(fiche);
            enregistrer(saisie);
        }

        @Override
        public Optional<SaisieEnCours> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(saisie -> saisie.etablissement().equals(contexte.etablissement()))
                    .map(Saisies::copie);
        }

        @Override
        public List<SaisieEnCours> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
            return contenu.values().stream()
                    .filter(saisie -> saisie.etablissement().equals(contexte.etablissement()))
                    .filter(saisie -> saisie.usager().equals(usager))
                    .sorted(Comparator.comparing(SaisieEnCours::modifieeA).reversed())
                    .limit(limite).map(Saisies::copie).toList();
        }
    }

    public static final class Retraits implements DepotRetraitsDeVersions {

        public final List<RetraitDeVersion> contenu = new ArrayList<>();

        @Override
        public void consigner(RetraitDeVersion retrait) {
            contenu.add(retrait);
        }

        @Override
        public List<RetraitDeVersion> retraits(ContexteAutorisation contexte, String code) {
            return contenu.stream().filter(retrait -> retrait.etablissement().equals(contexte.etablissement()))
                    .filter(retrait -> retrait.code().equals(code)).toList();
        }
    }

    public static final class Profils implements DepotProfils {

        public final List<ProfilUtilisateur> contenu = new ArrayList<>();

        @Override
        public void enregistrer(ProfilUtilisateur profil) {
            contenu.add(profil);
        }

        @Override
        public Optional<ProfilUtilisateur> parIdentifiant(String identifiantUtilisateur,
                                                          IdentifiantEtablissement etablissement) {
            return contenu.stream().filter(profil -> profil.identifiantUtilisateur().equals(identifiantUtilisateur))
                    .filter(profil -> profil.etablissement().equals(etablissement)).findFirst();
        }

        @Override
        public List<ProfilUtilisateur> parIdentifiants(Collection<String> identifiants,
                                                       IdentifiantEtablissement etablissement) {
            return contenu.stream().filter(profil -> identifiants.contains(profil.identifiantUtilisateur())).toList();
        }
    }
}
