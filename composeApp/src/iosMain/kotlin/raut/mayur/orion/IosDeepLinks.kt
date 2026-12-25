package raut.mayur.orion

import com.eygraber.uri.Uri
import raut.mayur.domain.data.model.intent.GenericIntent
import raut.mayur.orion.viewModel.SharedViewModel
import org.koin.mp.KoinPlatform.getKoin

fun handleIosUrl(url: String) {
    getKoin().get<SharedViewModel>().setIntent(GenericIntent(data = Uri.parse(url)))
}
