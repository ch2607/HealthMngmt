package  com.example.HealthMngmt

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class HomeFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: HealthTipsAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_home, container, false)
        recyclerView = view.findViewById(R.id.recyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        loadTips()
        return view
    }

    private fun loadTips() {
        if (isInternetAvailable(requireContext())) {
            thread {
                try {
                    val url = URL("https://ch2607.github.io/nutrition-data/health_tips.json")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.connect()
                    val jsonString = connection.inputStream.bufferedReader().use { it.readText() }
                    val tips = parseJson(jsonString)

                    activity?.runOnUiThread {
                        adapter = HealthTipsAdapter(tips)
                        recyclerView.adapter = adapter
                    }
                } catch (e: Exception) {
                   loadLocalTips()
                }
            }
        } else {
            loadLocalTips()
        }
    }

    private fun loadLocalTips() {
        val inputStream: InputStream = requireContext().assets.open("health_tips.json")
        val jsonString = inputStream.bufferedReader().use { it.readText() }
        val tips = parseJson(jsonString)

        activity?.runOnUiThread {
            adapter = HealthTipsAdapter(tips)
            recyclerView.adapter = adapter
        }
    }

    private fun parseJson(jsonString: String): List<HealthTip> {
        val gson = Gson()
        val listType = object : TypeToken<List<HealthTip>>() {}.type
        return gson.fromJson(jsonString, listType)
    }

    private fun isInternetAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        return activeNetwork.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
