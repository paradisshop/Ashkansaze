package ir.ashkansaze.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

private const val BASE_URL = "https://ashkansaze.ir/wp-json/ashkan-sazeh-app/v1/"

data class Category(val id: Int, val name: String, val slug: String, val count: Int)
data class CategoriesResponse(val items: List<Category> = emptyList())
data class Pagination(val page: Int = 1, val per_page: Int = 20, val total: Int = 0, val pages: Int = 0)
data class ListingMeta(
    val price: String? = "", val deposit: String? = "", val rent: String? = "",
    val area: String? = "", val rooms: String? = "", val location: String? = "",
    val phone: String? = "", val vehicle_brand: String? = "", val vehicle_model: String? = "",
    val vehicle_year: String? = "", val vehicle_mileage: String? = ""
)
data class Listing(
    val id: Int, val title: String = "", val description: String = "",
    val date: String? = "", val section: String? = "", val deal: String? = "",
    val kind: String? = "", val image: String? = "", val gallery: List<String> = emptyList(),
    val meta: ListingMeta = ListingMeta(), val url: String? = ""
)
data class ListingsResponse(val items: List<Listing> = emptyList(), val pagination: Pagination? = null)
data class SubmitResponse(val success: Boolean = false, val status: String? = null, val message: String? = null, val id: Int? = null)

interface AshkanApi {
    @GET("app-info") suspend fun info(): Map<String, Any>
    @GET("categories") suspend fun categories(): CategoriesResponse
    @GET("listings") suspend fun listings(
        @Query("section") section: String? = null,
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20
    ): ListingsResponse
    @GET("listings/{id}") suspend fun listing(@Path("id") id: Int): Listing
    @POST("listings") suspend fun submit(@Body body: Map<String, @JvmSuppressWildcards Any?>): SubmitResponse
}
object ApiClient {
    val api: AshkanApi by lazy {
        Retrofit.Builder().baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(AshkanApi::class.java)
    }
}
class AppViewModel : ViewModel() {
    var listings by mutableStateOf<List<Listing>>(emptyList()); private set
    var categories by mutableStateOf<List<Category>>(emptyList()); private set
    var selected by mutableStateOf<Listing?>(null); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var notice by mutableStateOf<String?>(null); private set

    fun load(section: String? = null, query: String? = null) {
        viewModelScope.launch {
            loading = true; error = null
            try { listings = ApiClient.api.listings(section, query).items }
            catch (e: Exception) { error = e.localizedMessage ?: "خطا در دریافت آگهی‌ها" }
            finally { loading = false }
        }
    }
    fun loadCategories() {
        viewModelScope.launch {
            try { categories = ApiClient.api.categories().items }
            catch (e: Exception) { error = e.localizedMessage ?: "خطا در دریافت دسته‌بندی‌ها" }
        }
    }
    fun detail(id: Int) {
        viewModelScope.launch {
            loading = true; error = null
            try { selected = ApiClient.api.listing(id) }
            catch (e: Exception) { error = e.localizedMessage ?: "خطا در دریافت جزئیات آگهی" }
            finally { loading = false }
        }
    }
    fun submit(values: Map<String, Any?>) {
        viewModelScope.launch {
            loading = true; error = null; notice = null
            try { notice = ApiClient.api.submit(values).message ?: "درخواست ثبت شد." }
            catch (e: Exception) { error = e.localizedMessage ?: "ثبت آگهی ناموفق بود" }
            finally { loading = false }
        }
    }
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AshkanTheme { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { AshkanApp() } } }
    }
}
@Composable fun AshkanTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF174A7E),
        secondary = androidx.compose.ui.graphics.Color(0xFF16A6A1),
        background = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surface = androidx.compose.ui.graphics.Color.White)
    MaterialTheme(colorScheme = colors, content = content)
}
@Composable fun AshkanApp(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    LaunchedEffect(Unit) { vm.load(); vm.loadCategories() }
    Scaffold(bottomBar = {
        NavigationBar {
            NavigationBarItem(selected = nav.currentDestination?.route == "home",
                onClick = { nav.navigate("home") { popUpTo("home") { inclusive = true } } },
                icon = { Icon(Icons.Default.Home, null) }, label = { Text("خانه") })
            NavigationBarItem(selected = nav.currentDestination?.route == "categories",
                onClick = { nav.navigate("categories") }, icon = { Icon(Icons.Default.Category, null) }, label = { Text("دسته‌ها") })
            NavigationBarItem(selected = nav.currentDestination?.route == "submit",
                onClick = { nav.navigate("submit") }, icon = { Icon(Icons.Default.AddCircle, null) }, label = { Text("ثبت آگهی") })
        }
    }) { padding ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(vm, onOpen = { nav.navigate("detail/$it") }, onSearch = { vm.load(query = it) }) }
            composable("categories") { CategoriesScreen(vm, onSelect = { vm.load(section = it); nav.navigate("home") }) }
            composable("submit") { SubmitScreen(vm) }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) {
                val id = it.arguments?.getInt("id") ?: 0
                LaunchedEffect(id) { vm.detail(id) }
                DetailScreen(vm)
            }
        }
    }
}
@Composable fun HomeScreen(vm: AppViewModel, onOpen: (Int) -> Unit, onSearch: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("اشکان سازه", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("آگهی‌های املاک و وسایل نقلیه", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
            placeholder = { Text("جستجو در آگهی‌ها") }, singleLine = true,
            trailingIcon = { IconButton(onClick = { onSearch(query) }) { Icon(Icons.Default.Search, null) } })
        Spacer(Modifier.height(12.dp))
        Status(vm)
        if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(vm.listings) { item -> ListingCard(item) { onOpen(item.id) } }
            if (!vm.loading && vm.listings.isEmpty() && vm.error == null) item { EmptyState("هنوز آگهی‌ای برای نمایش دریافت نشده است.") }
        }
    }
}
@Composable fun ListingCard(item: Listing, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!item.image.isNullOrBlank()) AsyncImage(item.image, null, Modifier.size(112.dp).padding(2.dp))
            else Surface(Modifier.size(112.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.HomeWork, null) }
            }
            Column(Modifier.weight(1f)) {
                Text(item.title, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(listOfNotNull(item.section, item.deal, item.kind).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(6.dp))
                val price = item.meta.price?.takeIf { it.isNotBlank() }
                if (price != null) Text("قیمت: $price", fontWeight = FontWeight.SemiBold)
                val location = item.meta.location?.takeIf { it.isNotBlank() }
                if (location != null) Text(location, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
@Composable fun CategoriesScreen(vm: AppViewModel, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("دسته‌بندی‌ها", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Status(vm)
        if (vm.categories.isEmpty()) {
            listOf("املاک", "خودرو", "موتور سیکلت").forEach { name ->
                ElevatedCard(onClick = { onSelect(name) }, Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    ListItem(headlineContent = { Text(name) }, leadingContent = { Icon(Icons.Default.Category, null) })
                }
            }
        } else vm.categories.forEach { c ->
            ElevatedCard(onClick = { onSelect(c.name) }, Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                ListItem(headlineContent = { Text(c.name) }, supportingContent = { Text("${c.count} آگهی") },
                    leadingContent = { Icon(Icons.Default.Category, null) })
            }
        }
    }
}
@Composable fun DetailScreen(vm: AppViewModel) {
    val item = vm.selected
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Status(vm)
        if (vm.loading) CircularProgressIndicator()
        if (item != null) {
            LazyColumn {
                if (item.gallery.isNotEmpty()) item {
                    AsyncImage(item.gallery.first(), null, Modifier.fillMaxWidth().height(230.dp))
                } else if (!item.image.isNullOrBlank()) item { AsyncImage(item.image, null, Modifier.fillMaxWidth().height(230.dp)) }
                item {
                    Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(item.description)
                    Spacer(Modifier.height(12.dp))
                    Text("اطلاعات آگهی", fontWeight = FontWeight.Bold)
                    Text("دسته: ${item.section.orEmpty()}")
                    Text("نوع معامله: ${item.deal.orEmpty()}")
                    Text("نوع ملک: ${item.kind.orEmpty()}")
                    Text("قیمت: ${item.meta.price.orEmpty()}")
                    Text("موقعیت: ${item.meta.location.orEmpty()}")
                    Text("متراژ: ${item.meta.area.orEmpty()}")
                    Text("تلفن: ${item.meta.phone.orEmpty()}")
                }
            }
        } else if (!vm.loading) EmptyState("جزئیات آگهی در دسترس نیست.")
    }
}
@Composable fun SubmitScreen(vm: AppViewModel) {
    var section by remember { mutableStateOf("املاک") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var deal by remember { mutableStateOf("فروش") }
    var kind by remember { mutableStateOf("آپارتمان") }
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var mileage by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("ثبت آگهی", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Status(vm)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("نوع آگهی")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("املاک", "خودرو", "موتور سیکلت").forEach { s ->
                        FilterChip(selected = section == s, onClick = { section = s }, label = { Text(s) })
                    }
                }
            }
            item { Field("عنوان آگهی *", title) { title = it } }
            item { Field("توضیحات", description) { description = it; } }
            item { Field("شماره تماس *", phone) { phone = it } }
            item { Field("موقعیت / شهر", location) { location = it } }
            if (section == "املاک") {
                item { Field("نوع معامله *", deal) { deal = it } }
                item { Field("نوع ملک *", kind) { kind = it } }
                item { Field("قیمت", price) { price = it } }
                item { Field("متراژ", area) { area = it } }
            } else {
                item { Field("برند *", brand) { brand = it } }
                item { Field("مدل *", model) { model = it } }
                item { Field("سال ساخت *", year) { year = it } }
                item { Field("کارکرد *", mileage) { mileage = it } }
                item { Field("قیمت *", price) { price = it } }
                if (section == "موتور سیکلت") item { Field("حجم موتور *", engine) { engine = it } }
            }
            item {
                Button(onClick = {
                    val payload = mutableMapOf<String, Any?>(
                        "section" to section, "title" to title, "description" to description,
                        "phone" to phone, "location" to location, "price" to price
                    )
                    if (section == "املاک") { payload["deal"] = deal; payload["kind"] = kind; payload["area"] = area }
                    else {
                        payload["vehicle_brand"] = brand; payload["vehicle_model"] = model
                        payload["vehicle_year"] = year; payload["vehicle_mileage"] = mileage
                        if (section == "موتور سیکلت") payload["vehicle_engine"] = engine
                    }
                    vm.submit(payload)
                }, Modifier.fillMaxWidth(), enabled = !vm.loading && title.isNotBlank() && phone.isNotBlank()) {
                    if (vm.loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("ارسال آگهی برای بررسی")
                }
                Text("آگهی پس از تأیید مدیر سایت منتشر می‌شود.", style = MaterialTheme.typography.bodySmall)
                vm.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}
@Composable fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = label != "توضیحات")
}
@Composable fun Status(vm: AppViewModel) {
    vm.error?.let { Text("خطا: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
}
@Composable fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { Text(message) }
}
