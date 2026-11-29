package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.WorkforceRepository
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.PayrollScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ChamCongTheme
import com.example.viewmodel.UiState
import com.example.viewmodel.WorkforceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTagName: String
) {
    ATTENDANCE(R.string.nav_attendance, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck, "tab_attendance"),
    EMPLOYEES(R.string.nav_employees, Icons.Rounded.Groups, Icons.Outlined.Groups, "tab_employees"),
    PAYROLL(R.string.nav_payroll, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "tab_payroll"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChamCongTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedWorkforceShell(
                currentUser = user,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkforceShell(
    currentUser: FirebaseUser,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WorkforceViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                WorkforceViewModel(WorkforceRepository(db), currentUser.uid)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(MainTab.ATTENDANCE) }
    var openAddEmployeeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back button on secondary tabs returns to Attendance tab
    BackHandler(enabled = activeTab != MainTab.ATTENDANCE) {
        activeTab = MainTab.ATTENDANCE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (activeTab == MainTab.EMPLOYEES) {
                    FloatingActionButton(
                        onClick = { openAddEmployeeSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_add_employee")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add_employee)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTagName)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTagName)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .fillMaxHeight()
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val snapshot = state.data
                                when (activeTab) {
                                    MainTab.ATTENDANCE -> AttendanceScreen(
                                        snapshot = snapshot,
                                        isSaving = isSaving,
                                        onSelectDate = viewModel::selectDate,
                                        onShiftDate = viewModel::shiftSelectedDate,
                                        onSelectToday = viewModel::selectToday,
                                        onQuickCheckIn = { emp, rec ->
                                            viewModel.quickCheckIn(emp, rec, snapshot.settings)
                                        },
                                        onQuickCheckOut = { emp, rec ->
                                            viewModel.quickCheckOut(emp, rec, snapshot.settings)
                                        },
                                        onMarkAllPresent = { viewModel.markAllActivePresent(snapshot) },
                                        onSaveAttendance = { empId, status, checkIn, checkOut, units, hours, ot, bonus, penalty, note, onDone ->
                                            viewModel.saveAttendance(
                                                employeeId = empId,
                                                date = snapshot.selectedDate,
                                                status = status,
                                                checkInTime = checkIn,
                                                checkOutTime = checkOut,
                                                workUnits = units,
                                                workedHours = hours,
                                                overtimeHours = ot,
                                                dailyBonus = bonus,
                                                dailyPenalty = penalty,
                                                note = note,
                                                onSuccess = onDone
                                            )
                                        },
                                        onDeleteAttendance = viewModel::deleteAttendance,
                                        onNavigateToEmployees = {
                                            activeTab = MainTab.EMPLOYEES
                                            openAddEmployeeSheet = true
                                        }
                                    )

                                    MainTab.EMPLOYEES -> EmployeesScreen(
                                        snapshot = snapshot,
                                        isSaving = isSaving,
                                        showAddSheetExternal = openAddEmployeeSheet,
                                        onDismissExternalAdd = { openAddEmployeeSheet = false },
                                        onSaveEmployee = viewModel::saveEmployee,
                                        onToggleActive = viewModel::toggleEmployeeActive,
                                        onDeleteEmployee = viewModel::deleteEmployee
                                    )

                                    MainTab.PAYROLL -> PayrollScreen(
                                        snapshot = snapshot,
                                        isSaving = isSaving,
                                        onShiftMonth = viewModel::shiftPayrollMonth,
                                        onSavePayrollAdjustment = viewModel::savePayrollAdjustment,
                                        onNavigateToEmployees = {
                                            activeTab = MainTab.EMPLOYEES
                                            openAddEmployeeSheet = true
                                        }
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        userDisplayName = currentUser.displayName,
                                        userEmail = currentUser.email,
                                        settings = snapshot.settings,
                                        isSaving = isSaving,
                                        onSaveSettings = viewModel::saveSettings,
                                        onSignOutClick = {
                                            signOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onSignOutComplete = onSignedOut
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
