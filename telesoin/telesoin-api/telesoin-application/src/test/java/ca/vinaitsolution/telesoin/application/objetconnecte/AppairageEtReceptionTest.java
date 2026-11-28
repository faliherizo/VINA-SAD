package ca.vinaitsolution.telesoin.application.objetconnecte;

import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementManquant;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.objetconnecte.AppairageAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Appairage d'un appareil et réception de ses trames.
 *
 * <p>L'appairage est le seul lien entre un objet et une personne : c'est par le numéro de série
 * qu'une trame retrouve son dossier. Un appareil réattribué sans que l'appairage précédent soit
 * clos enverrait ses mesures au dossier de la personne précédente — une erreur qui ne se voit pas,
 * puisque les valeurs restent plausibles.
 *
 * <p>Côté réception, la règle est que <strong>toute trame est archivée, même refusée</strong>. Une
 * trame écartée en silence est exactement ce qu'il faut pouvoir consulter quand les mesures d'un
 * usager cessent d'arriver sans que rien ne le signale.
 */
@DisplayName("Appairage et réception des trames")
class AppairageEtReceptionTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final String OXYMETRE = "BLE-OXYMETRE-GENERIQUE";

    private DepotsEnMemoire.ObjetsConnectes objets;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Mesures mesuresRecues;
    private DepotsEnMemoire.Alertes alertesRecues;
    private DepotsEnMemoire.Protocoles protocolesDuSuivi;
    private ConnecterUnAppareil connecter;
    private RecevoirUneTrame recevoir;
    /** Ce que disent les consentements par finalité; chaque test peut le changer après la préparation. */
    private ConsentementsParFinalite politique;

    private ConsentementsParFinalite parFinalite() {
        return (etablissement, usager, traitement) -> politique.verifier(etablissement, usager, traitement);
    }

    @BeforeEach
    void preparer() {
        objets = new DepotsEnMemoire.ObjetsConnectes();
        episodes = new DepotsEnMemoire.Episodes();
        protocolesDuSuivi = new DepotsEnMemoire.Protocoles();
        DepotsEnMemoire.Protocoles protocoles = protocolesDuSuivi;
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        politique = ConsentementsParFinaliteDEssai.toutAdmis();

        connecter = new ConnecterUnAppareil(objets, episodes, parFinalite(), horloge);
        mesuresRecues = new DepotsEnMemoire.Mesures();
        alertesRecues = new DepotsEnMemoire.Alertes();
        recevoir = new RecevoirUneTrame(objets, new EnregistrerMesureRecue(
                mesuresRecues, new DepotsEnMemoire.MesuresAttendues(), alertesRecues, episodes,
                protocoles, horloge, new DepotsEnMemoire.Questionnaires()), parFinalite());

        protocoles.enregistrerSeuils(JeuDeSeuils.initial(USAGER,
                MAINTENANT.minus(Duration.ofDays(20)), "pilote.clinique",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("magasinier", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation magasinier() {
        return contexte(CAPITALE, Role.ROLE_TS_PARC);
    }

    private void ouvrirUnEpisode() {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    private static TrameRecue trame(String numeroDeSerie, String codeModele, String hexadecimal) {
        return new TrameRecue(numeroDeSerie, codeModele,
                HexFormat.of().parseHex(hexadecimal.replace(" ", "")),
                Map.of("caracteristiqueGatt", "0x2A5E"), MAINTENANT);
    }

    @Nested
    @DisplayName("Appairage")
    class Appairage {

        @Test
        @DisplayName("16.18 : sans consentement aux objets connectés, l'appairage est refusé, motif en clair")
        void sansConsentement() {
            ouvrirUnEpisode();
            politique = ConsentementsParFinaliteDEssai.refuse(TraitementSoumisAuConsentement.OBJETS_CONNECTES, USAGER);

            assertThatThrownBy(() -> connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER))
                    .isInstanceOf(ConsentementManquant.class)
                    .hasMessageContaining("la collecte de mesures par un objet connecté");
            assertThat(connecter.appairagesDe(magasinier(), USAGER)).isEmpty();
        }

        @Test
        @DisplayName("un appareil s'apparie à un usager suivi et se relit")
        void apparier() {
            ouvrirUnEpisode();

            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.numeroDeSerie()).isEqualTo("OX-1");
                        assertThat(vue.codeModele()).isEqualTo(OXYMETRE);
                        assertThat(vue.usager()).isEqualTo(USAGER.toString());
                        assertThat(vue.appairePar()).isEqualTo("magasinier");
                        assertThat(vue.actif()).isTrue();
                        assertThat(vue.termineA()).isNull();
                    });
        }

        @Test
        @DisplayName("la fiche du modèle est jointe à l'appairage : fabricant, famille, protocole")
        void ficheDuModeleJointe() {
            /*
             * L'appairage ne retient que le code du modèle ; tout le reste vient du catalogue au
             * moment de la lecture. C'est ce qui permet de corriger une fiche fabricant sans
             * reprendre les appairages — et c'est aussi ce qui fait qu'une jointure fautive rendrait
             * un écran de champs vides sans qu'aucune requête n'échoue.
             */
            ouvrirUnEpisode();
            ModeleAppareil modele = CatalogueDesModeles.parCode(OXYMETRE).orElseThrow();

            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.fabricant()).isEqualTo(modele.fabricant());
                        assertThat(vue.modele()).isEqualTo(modele.modele());
                        assertThat(vue.famille()).isEqualTo(modele.famille().libelle());
                        assertThat(vue.protocole()).isEqualTo(modele.protocole().libelle());
                        assertThat(vue.format()).isEqualTo(modele.format().libelle());
                    });
        }

        @Test
        @DisplayName("un appairage dont le modèle a quitté le catalogue reste lisible, sans sa fiche")
        void modeleRetireDuCatalogue() {
            /*
             * Situation réelle et durable : un modèle est retiré du catalogue, ses appairages
             * historiques demeurent. L'écran doit continuer de dire quel appareil était chez qui,
             * même s'il ne peut plus dire qui le fabriquait. Lever ici effacerait l'historique
             * d'un parc entier au premier retrait de référence.
             */
            objets.enregistrerAppairage(AppairageAppareil.reconstituer("OX-9", "MODELE-DISPARU",
                    USAGER, CAPITALE, "magasinier", MAINTENANT.minus(Duration.ofDays(200)),
                    null, null));

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.numeroDeSerie()).isEqualTo("OX-9");
                        assertThat(vue.codeModele()).isEqualTo("MODELE-DISPARU");
                        assertThat(vue.actif()).as("l'appairage reste actif").isTrue();
                        assertThat(vue.fabricant()).isNull();
                        assertThat(vue.modele()).isNull();
                        assertThat(vue.famille()).isNull();
                        assertThat(vue.protocole()).isNull();
                        assertThat(vue.format()).isNull();
                    });
        }

        @Test
        @DisplayName("une clôture est bien écrite, non seulement appliquée en mémoire")
        void clotureEcrite() {
            // L'objet est muté puis enregistré. Sans l'écriture, la clôture ne survivrait pas à la
            // requête — l'appareil paraîtrait libéré à l'écran et resterait pris en base.
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            connecter.clore(magasinier(), "OX-1", "retour au magasin");

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.actif()).isFalse();
                        assertThat(vue.termineA()).isEqualTo(MAINTENANT);
                        assertThat(vue.motifDeFin()).isEqualTo("retour au magasin");
                    });
        }

        @Test
        @DisplayName("un modèle absent du catalogue est refusé en renvoyant au catalogue")
        void modeleInconnu() {
            ouvrirUnEpisode();

            assertThatThrownBy(() -> connecter.appairer(magasinier(), "OX-1", "INEXISTANT", USAGER))
                    .isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("catalogue");
        }

        @Test
        @DisplayName("apparier à quelqu'un qui n'est pas suivi est refusé")
        void sansSuiviOuvert() {
            // L'appareil émettrait des mesures que personne ne regarderait — et l'usager croirait
            // être surveillé.
            assertThatThrownBy(() -> connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("personne ne regarderait");
        }

        @Test
        @DisplayName("un appareil déjà apparié ne se réattribue pas à un autre usager sans clôture")
        void dejaApparie() {
            /*
             * Sans cette clôture, les mesures du nouvel usager iraient au dossier du précédent. Les
             * valeurs resteraient plausibles, et rien ne signalerait l'erreur.
             */
            ouvrirUnEpisode();
            IdentifiantUsager autre = IdentifiantUsager.de("22222222-2222-4222-8222-222222222222");
            episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(autre, CAPITALE, "MPOC-STD", 1, null),
                    MAINTENANT.minus(Duration.ofDays(5)), "pilote.clinique"));
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThatThrownBy(() -> connecter.appairer(magasinier(), "OX-1", OXYMETRE, autre))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà apparié à un autre usager")
                    .hasMessageContaining("Clôturez l'appairage")
                    .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif()).hasValueSatisfying(motif ->
                            assertThat(motif.cle())
                                    .isEqualTo("refus.application.objetconnecte.appareil-apparie-autre-usager")));
            assertThat(connecter.appairagesDe(magasinier(), autre)).isEmpty();
        }

        @Test
        @DisplayName("redemander le même appairage au même usager réussit sans rien changer (constat 3 du banc d'objets)")
        void memeAppairageIdempotent() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).as("aucun second appairage")
                    .singleElement().satisfies(vue -> assertThat(vue.actif()).isTrue());
        }

        @Test
        @DisplayName("le même usager sous un autre modèle : refus qui nomme le modèle apparié, non « un autre usager »")
        void memeUsagerAutreModele() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThatThrownBy(() -> connecter.appairer(magasinier(), "OX-1", "BLE-THERMO-GENERIQUE", USAGER))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà apparié à cet usager sous le modèle « BLE-OXYMETRE-GENERIQUE »")
                    .hasMessageNotContaining("un autre usager");
            assertThat(connecter.appairagesDe(magasinier(), USAGER)).singleElement()
                    .satisfies(vue -> assertThat(vue.codeModele()).isEqualTo(OXYMETRE));
        }

        @Test
        @DisplayName("apparié dans un autre établissement : « un autre usager », sans rien dire de cet appairage")
        void appairageAilleurs() {
            ouvrirUnEpisode();
            IdentifiantUsager dAbitibi = IdentifiantUsager.de("33333333-3333-4333-8333-333333333333");
            episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(dAbitibi, ABITIBI, "MPOC-STD", 1, null),
                    MAINTENANT.minus(Duration.ofDays(5)), "pilote.clinique"));
            connecter.appairer(contexte(ABITIBI, Role.ROLE_TS_PARC), "OX-1", OXYMETRE, dAbitibi);

            assertThatThrownBy(() -> connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà apparié à un autre usager");
        }

        @Test
        @DisplayName("une clôture libère l'appareil et consigne son motif")
        void clore() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            connecter.clore(magasinier(), "OX-1", "Fin de suivi");

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.actif()).isFalse();
                        assertThat(vue.motifDeFin()).isEqualTo("Fin de suivi");
                    });
            // Réappairage plus tard, comme dans la vie : l'appareil revient au parc, est
            // désinfecté, puis repart chez quelqu'un. Les deux appairages coexistent, et c'est
            // ainsi qu'on retrouve à qui l'appareil appartenait lors d'une mesure ancienne.
            ConnecterUnAppareil leLendemain = new ConnecterUnAppareil(objets, episodes, parFinalite(),
                    Clock.fixed(MAINTENANT.plus(Duration.ofDays(1)), ZoneOffset.UTC));
            leLendemain.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThat(connecter.appairagesDe(magasinier(), USAGER)).hasSize(2);
        }

        @Test
        @DisplayName("clore un appairage inexistant, ou d'ailleurs, est introuvable")
        void clotureIntrouvable() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThatThrownBy(() -> connecter.clore(magasinier(), "OX-INEXISTANT", "Motif"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> connecter.clore(
                    contexte(ABITIBI, Role.ROLE_TS_PARC), "OX-1", "Motif"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'agent d'inscription apparie, et voit donc la liste des appairages")
        void lAgentDInscription() {
            /*
             * Refuser la liste à qui peut apparier produit un écran dont la seule action possible
             * est aveugle — c'est ce qui se produisait, l'agent ouvrant la page pour n'y lire qu'un
             * refus.
             */
            ouvrirUnEpisode();
            ContexteAutorisation inscription = contexte(CAPITALE, Role.ROLE_TS_INSCRIPTION);

            connecter.appairer(inscription, "OX-1", OXYMETRE, USAGER);

            assertThat(connecter.lister(inscription, Pagination.premiere()).elements()).hasSize(1);
        }

        @Test
        @DisplayName("sans habilitation, ni appairage ni lecture")
        void sansHabilitation() {
            ouvrirUnEpisode();
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> connecter.appairer(sansDroit, "OX-1", OXYMETRE, USAGER))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> connecter.clore(sansDroit, "OX-1", "Motif"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> connecter.appairagesDe(sansDroit, USAGER))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> connecter.lister(sansDroit, Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Réception d'une trame")
    class Reception {

        @Test
        @DisplayName("16.18 : une révocation après l'appairage refuse la trame suivante, sans la décoder ni l'archiver")
        void revocationApresLAppairage() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);
            politique = ConsentementsParFinaliteDEssai.refuse(TraitementSoumisAuConsentement.OBJETS_CONNECTES, USAGER);

            assertThatThrownBy(() -> recevoir.executer(trame("OX-1", OXYMETRE, "00 6100 4800")))
                    .isInstanceOf(ConsentementManquant.class)
                    .hasMessageContaining("« Essai »");
            assertThat(mesuresRecues.contenu).isEmpty();
            assertThat(objets.archive).isEmpty();
        }

        @Test
        @DisplayName("une trame appariée est décodée, enregistrée et archivée")
        void trameDecodee() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            // Indicateurs 0x00, SFLOAT 0x0061 → 97 %, SFLOAT 0x0048 → 72 battements par minute.
            RecevoirUneTrame.ResultatReception resultat =
                    recevoir.executer(trame("OX-1", OXYMETRE, "00 6100 4800"));

            assertThat(resultat.numeroDeSerie()).isEqualTo("OX-1");
            assertThat(resultat.usager()).isEqualTo(USAGER.toString());
            assertThat(resultat.mesuresEnregistrees()).isEqualTo(2);
            assertThat(resultat.parametres()).contains("SATURATION_OXYGENE", "FREQUENCE_CARDIAQUE");
            assertThat(objets.archive).singleElement()
                    .satisfies(archivee -> assertThat(archivee.resultat()).isEqualTo("DECODEE"));
        }

        @Test
        @DisplayName("une mesure relayée par la voix n'est pas consignée comme instrumentale")
        void relaisVocalMarqueLaCollecte() {
            /*
             * La distinction importe pour l'évaluation, qui compare l'adhésion selon le mode de
             * collecte. Les confondre créditerait l'appareil d'une fiabilité qui est en réalité
             * celle de l'usager lisant son écran à voix haute — et ferait conclure qu'un capteur
             * fonctionne bien là où c'est une personne qui compense.
             */
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "REL-1", "RELAIS-VOCAL", USAGER);

            recevoir.executer(new TrameRecue("REL-1", "RELAIS-VOCAL", new byte[0],
                    Map.of("parametre", "SATURATION_OXYGENE", "valeur", "95"), MAINTENANT));

            assertThat(mesuresRecues.contenu).singleElement()
                    .extracting(mesure -> mesure.modeCollecte())
                    .isEqualTo(ModeCollecte.RELAIS_TELEPHONIQUE);
        }

        @Test
        @DisplayName("le compte d'alertes est celui des alertes réellement déclenchées")
        void compteDesAlertes() {
            // Le nombre part au journal d'exploitation et sert à mesurer le bruit d'alerte. Un
            // compte faux ferait resserrer ou relâcher des seuils sur une base imaginaire.
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);
            // Sans règle, aucun seuil ne déclenche : le protocole doit en porter une.
            protocolesDuSuivi.regles = List.of(new RegleAlerte.HorsSeuil("SPO2-BAS",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE));

            // Saturation à 88 %, sous le plancher de 92 : une alerte, et une seule.
            RecevoirUneTrame.ResultatReception resultat =
                    recevoir.executer(trame("OX-1", OXYMETRE, "00 5800 4800"));

            assertThat(resultat.alertesGenerees()).isEqualTo(alertesRecues.contenu.size());
            assertThat(resultat.alertesGenerees()).isPositive();
        }

        @Test
        @DisplayName("une trame d'un appareil non apparié est archivée avant d'être refusée")
        void appareilNonApparie() {
            /*
             * L'archivage précède le refus : c'est exactement ce qu'il faut pouvoir consulter pour
             * comprendre pourquoi les mesures d'un usager n'arrivent pas. Refuser sans trace
             * laisserait l'équipe sans aucun élément.
             */
            assertThatThrownBy(() -> recevoir.executer(trame("OX-INCONNU", OXYMETRE, "00 6100 4800")))
                    .isInstanceOf(RessourceIntrouvable.class);

            assertThat(objets.archive).singleElement().satisfies(archivee -> {
                assertThat(archivee.resultat()).isEqualTo("APPAREIL_NON_APPAIRE");
                assertThat(archivee.numeroDeSerie()).isEqualTo("OX-INCONNU");
            });
        }

        @Test
        @DisplayName("une trame annonçant un autre modèle que l'appairage est refusée et archivée")
        void modeleDiscordant() {
            // Décoder avec le mauvais décodeur produirait des valeurs plausibles et fausses : c'est
            // le pire des cas, puisque rien en aval ne les distingue de vraies mesures.
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            assertThatThrownBy(() -> recevoir.executer(
                    trame("OX-1", "BLE-THERMO-GENERIQUE", "00 6100 4800")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("annonce");

            assertThat(objets.archive).singleElement().satisfies(archivee ->
                    assertThat(archivee.resultat()).isEqualTo("MODELE_DISCORDANT"));
        }

        @Test
        @DisplayName("une trame indécodable est archivée avec la raison du refus")
        void decodageRefuse() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);

            // SFLOAT 0x07FF : « non disponible ». Le prendre pour un nombre donnerait 2047 %.
            assertThatThrownBy(() -> recevoir.executer(trame("OX-1", OXYMETRE, "00 FF07 4800")))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThat(objets.archive).singleElement().satisfies(archivee ->
                    assertThat(archivee.resultat()).startsWith("DECODAGE_REFUSE"));
        }

        @Test
        @DisplayName("les trames archivées se relisent, filtrées par appareil")
        void relireLArchive() {
            ouvrirUnEpisode();
            connecter.appairer(magasinier(), "OX-1", OXYMETRE, USAGER);
            recevoir.executer(trame("OX-1", OXYMETRE, "00 6100 4800"));

            Pagination premiere = Pagination.premiere();
            assertThat(objets.trames(magasinier(), "OX-1", premiere).elements()).hasSize(1);
            assertThat(objets.trames(magasinier(), "OX-AUTRE", premiere).elements()).isEmpty();
            assertThat(objets.trames(magasinier(), null, premiere).elements())
                    .extracting(DepotObjetsConnectes.TrameArchivee::codeModele)
                    .containsExactly(OXYMETRE);
        }
    }
}
