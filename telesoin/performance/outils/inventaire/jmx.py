"""Éléments d'un plan JMeter 5.6 : chaque fonction rend un élément et son arbre (« hashTree ») en XML.

Le format est celui qu'écrit JMeter lui-même, afin que le plan s'ouvre et s'enregistre dans l'interface
graphique sans différence.
"""
from xml.sax.saxutils import escape, quoteattr


def chaine(nom, valeur):
    return f'<stringProp name="{nom}">{escape(str(valeur))}</stringProp>'


def booleen(nom, valeur):
    return f'<boolProp name="{nom}">{"true" if valeur else "false"}</boolProp>'


def entier(nom, valeur):
    return f'<intProp name="{nom}">{valeur}</intProp>'


def element(balise, gui, nom, proprietes, enfants=()):
    entete = (f"<{balise} guiclass=\"{gui}\" testclass=\"{balise}\" testname={quoteattr(nom)} "
              'enabled="true">')
    return entete + "".join(proprietes) + f"</{balise}><hashTree>" + "".join(enfants) + "</hashTree>\n"


def plan(nom, commentaire, variables, enfants, en_serie):
    arguments = "".join(
        f'<elementProp name="{escape(cle)}" elementType="Argument">{chaine("Argument.name", cle)}'
        f'{chaine("Argument.value", valeur)}{chaine("Argument.metadata", "=")}</elementProp>'
        for cle, valeur in variables)
    proprietes = [chaine("TestPlan.comments", commentaire), booleen("TestPlan.functional_mode", False),
                  booleen("TestPlan.serialize_threadgroups", en_serie),
                  '<elementProp name="TestPlan.user_defined_variables" elementType="Arguments" '
                  'guiclass="ArgumentsPanel" testclass="Arguments" testname="Variables">'
                  f'<collectionProp name="Arguments.arguments">{arguments}</collectionProp></elementProp>']
    corps = element("TestPlan", "TestPlanGui", nom, proprietes, enfants)
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<jmeterTestPlan version="1.2" properties="5.0" '
            f'jmeter="5.6.3"><hashTree>{corps}</hashTree></jmeterTestPlan>\n')


def groupe(balise, nom, fils, iterations, enfants):
    """Groupe de fils (« ThreadGroup », « SetupThreadGroup ») à nombre d'itérations fixe."""
    boucle = ('<elementProp name="ThreadGroup.main_controller" elementType="LoopController" '
              'guiclass="LoopControlPanel" testclass="LoopController">'
              f'{booleen("LoopController.continue_forever", False)}{chaine("LoopController.loops", iterations)}'
              '</elementProp>')
    proprietes = [chaine("ThreadGroup.on_sample_error", "continue"), boucle, chaine("ThreadGroup.num_threads", fils),
                  chaine("ThreadGroup.ramp_time", "1"), booleen("ThreadGroup.scheduler", False),
                  chaine("ThreadGroup.duration", ""), chaine("ThreadGroup.delay", ""),
                  booleen("ThreadGroup.same_user_on_next_iteration", True)]
    gui = "SetupThreadGroupGui" if balise == "SetupThreadGroup" else "ThreadGroupGui"
    return element(balise, gui, nom, proprietes, enfants)


def controleur(nom, enfants):
    return element("GenericController", "LogicControllerGui", nom, [], enfants)


def si(nom, condition, enfants):
    return element("IfController", "IfControllerPanel", nom,
                   [chaine("IfController.condition", condition), booleen("IfController.evaluateAll", False),
                    booleen("IfController.useExpression", True)], enfants)


def une_fois(nom, enfants):
    return element("OnceOnlyController", "OnceOnlyControllerGui", nom, [], enfants)


def entetes(nom, paires):
    lignes = "".join(f'<elementProp name="" elementType="Header">{chaine("Header.name", cle)}'
                     f'{chaine("Header.value", valeur)}</elementProp>' for cle, valeur in paires)
    return element("HeaderManager", "HeaderPanel", nom, [f'<collectionProp name="HeaderManager.headers">{lignes}'
                                                         "</collectionProp>"])


def temoins(nom):
    return element("CookieManager", "CookiePanel", nom, ['<collectionProp name="CookieManager.cookies"/>',
                                                          booleen("CookieManager.clearEachIteration", False)])


def pause(nom, millisecondes):
    return element("ConstantTimer", "ConstantTimerGui", nom, [chaine("ConstantTimer.delay", millisecondes)])


def statut(nom, motif):
    """Le code de réponse doit correspondre au motif; « assume_success » : le motif seul décide."""
    return element("ResponseAssertion", "AssertionGui", nom, [
        f'<collectionProp name="Asserion.test_strings">{chaine("motif", motif)}</collectionProp>',
        chaine("Assertion.custom_message", "Statut hors de la classe admise"),
        chaine("Assertion.test_field", "Assertion.response_code"), booleen("Assertion.assume_success", True),
        entier("Assertion.test_type", 1)])


def script_avant(nom, script):
    return element("JSR223PreProcessor", "TestBeanGUI", nom, [
        chaine("scriptLanguage", "groovy"), chaine("parameters", ""), chaine("filename", ""),
        chaine("cacheKey", "true"), chaine("script", script)])


def script_apres(nom, script, parametres):
    return element("JSR223PostProcessor", "TestBeanGUI", nom, [
        chaine("scriptLanguage", "groovy"), chaine("parameters", parametres), chaine("filename", ""),
        chaine("cacheKey", "true"), chaine("script", script)])


def argument(nom, valeur, encoder):
    return (f'<elementProp name={quoteattr(nom)} elementType="HTTPArgument">'
            f'{booleen("HTTPArgument.always_encode", encoder)}{chaine("Argument.name", nom)}'
            f'{chaine("Argument.value", valeur)}{chaine("Argument.metadata", "=")}'
            f'{booleen("HTTPArgument.use_equals", True)}</elementProp>')


def requete(nom, methode, chemin, requete_http, enfants):
    """Échantillonneur HTTP. « requete_http » : arguments, corps brut ou fichiers (voir plan.py)."""
    proprietes = []
    if requete_http.get("corps") is not None:
        proprietes.append(booleen("HTTPSampler.postBodyRaw", True))
        arguments = argument("", requete_http["corps"], False)
    else:
        arguments = "".join(argument(cle, valeur, True) for cle, valeur in requete_http.get("arguments", []))
    proprietes.append('<elementProp name="HTTPsampler.Arguments" elementType="Arguments" '
                      'guiclass="HTTPArgumentsPanel" testclass="Arguments">'
                      f'<collectionProp name="Arguments.arguments">{arguments}</collectionProp></elementProp>')
    if requete_http.get("fichiers"):
        fichiers = "".join(
            f'<elementProp name={quoteattr(chemin_fichier)} elementType="HTTPFileArg">'
            f'{chaine("File.mimetype", type_mime)}{chaine("File.path", chemin_fichier)}'
            f'{chaine("File.paramname", champ)}</elementProp>'
            for champ, chemin_fichier, type_mime in requete_http["fichiers"])
        proprietes.append('<elementProp name="HTTPsampler.Files" elementType="HTTPFileArgs">'
                          f'<collectionProp name="HTTPFileArgs.files">{fichiers}</collectionProp></elementProp>')
        proprietes.append(booleen("HTTPSampler.DO_MULTIPART_POST", True))
    proprietes += [chaine("HTTPSampler.domain", "${hote}"), chaine("HTTPSampler.port", "${port}"),
                   chaine("HTTPSampler.protocol", "${protocole}"), chaine("HTTPSampler.path", chemin),
                   chaine("HTTPSampler.method", methode), booleen("HTTPSampler.follow_redirects", False),
                   booleen("HTTPSampler.use_keepalive", True)]
    return element("HTTPSamplerProxy", "HttpTestSampleGui", nom, proprietes, enfants)
